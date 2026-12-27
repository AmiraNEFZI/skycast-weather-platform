import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { catchError, distinctUntilChanged, forkJoin, map, of, switchMap, throwError } from 'rxjs';
import { SESSION } from '../../core/session/session-provider';
import { toApiError } from '../../core/auth/api-error';
import { NotificationApi, NotificationsApi } from './data/notifications-api';
import { AlertMetric, AlertOperator, AlertRuleDto, AlertRulesApi, alertMetrics, alertOperators } from './data/alert-rules-api';
import { AlertSubscriptionDto, NotificationChannel, notificationChannels, SubscriptionsApi } from './data/subscriptions-api';
import { remoteContent } from '../../shared/data/remote-content';
import { ContentState } from '../../shared/ui/content-state';
import { FormAction, formValues } from '../../shared/ui/form-action';
import { Modal } from '../../shared/ui/modal';
import { CITY_CATALOG } from '../locations/data/city-catalog';
import { City } from '../locations/location';

interface AlertRuleView extends AlertRuleDto {
  cityName: string;
}

const localRuleCityFixtures: readonly City[] = [
  { id: '1', name: 'Tunis', country: 'Tunisie', latitude: 36.8065, longitude: 10.1815, timezone: 'Africa/Tunis' },
  { id: '2', name: 'Sousse', country: 'Tunisie', latitude: 35.8256, longitude: 10.6084, timezone: 'Africa/Tunis' },
  { id: '4', name: 'Sfax', country: 'Tunisie', latitude: 34.7406, longitude: 10.7603, timezone: 'Africa/Tunis' },
  { id: '5', name: 'Monastir', country: 'Tunisie', latitude: 35.777, longitude: 10.8262, timezone: 'Africa/Tunis' },
  { id: '6', name: 'La Marsa', country: 'Tunisie', latitude: 36.8782, longitude: 10.3247, timezone: 'Africa/Tunis' },
  { id: '8', name: 'Ariana', country: 'Tunisie', latitude: 36.8625, longitude: 10.1956, timezone: 'Africa/Tunis' },
  { id: '9', name: 'Paris', country: 'France', latitude: 48.8566, longitude: 2.3522, timezone: 'Europe/Paris' },
];

@Component({
  selector: 'app-alerts-panel',
  imports: [DatePipe, ContentState, Modal],
  templateUrl: './alerts-panel.html',
  styles: `
    .filters { display: flex; flex-wrap: wrap; gap: .7rem; align-items: end; }
    .filters label, .profile-form label { display: grid; gap: .25rem; }
    .account-row p { margin: 0; }
    [aria-pressed=true] { background: var(--accent-soft); }
    .alerts-nav { align-items: center; }
    .alerts-nav button { gap: .45rem; }
    .rules-view { display: grid; gap: 1rem; }
    .rule-card, .notice-preview { border: 1px solid var(--line); border-radius: .75rem; padding: .85rem 1rem; }
    .rule-card + .rule-card { margin-top: .65rem; }
    .rule-heading { display: grid; grid-template-columns: minmax(0, 1fr) auto; gap: .55rem 1rem; align-items: center; }
    .rule-description { margin: .25rem 0 0; }
    .rule-actions { margin-top: .7rem; }
    .rule-actions button { padding: .4rem .65rem; }
    .rule-inactive { color: var(--muted); background: var(--background); }
    .city-results { display: grid; gap: .35rem; margin-top: .4rem; }
    .notice-title { margin: 0; }
    .notice-message { margin: .25rem 0; }
    @media (max-width: 40rem) {
      .rule-heading { grid-template-columns: minmax(0, 1fr); }
    }
  `,
})
export class AlertsPanel {
  private readonly cityCatalog = inject(CITY_CATALOG);
  protected readonly route = inject(ActivatedRoute);
  protected readonly tab = signal<'rules' | 'subscriptions' | 'notifications'>(
    this.route.snapshot.queryParamMap.get('onglet') === 'notifications' ? 'notifications' : 'rules',
  );

  protected readonly metricKeys = Object.keys(alertMetrics) as AlertMetric[];
  protected readonly operatorKeys = Object.keys(alertOperators) as AlertOperator[];
  protected readonly metrics = alertMetrics;
  protected readonly operators = alertOperators;
  protected readonly selectedMetric = signal<AlertMetric>('TEMPERATURE');
  protected readonly cityQuery = signal('');
  protected readonly selectedCity = signal<City | null>(null);
  protected readonly citySearchUsesFixtures = signal(false);
  protected readonly cityResults = toSignal(
    toObservable(this.cityQuery).pipe(
      map((value) => value.trim()),
      distinctUntilChanged(),
      switchMap((query) => query.length < 2
        ? of([] as readonly City[])
        : this.cityCatalog.search(query).pipe(
          map((cities) => {
            this.citySearchUsesFixtures.set(false);
            return cities;
          }),
          catchError(() => {
            this.citySearchUsesFixtures.set(true);
            const normalizedQuery = this.normalizeCityName(query);
            return of(localRuleCityFixtures.filter((city) =>
              this.normalizeCityName(city.name).includes(normalizedQuery),
            ));
          }),
        )),
    ),
    { initialValue: [] as readonly City[] },
  );

  private readonly ruleRevision = signal(0);
  protected readonly rules = remoteContent(this.ruleRevision, () => this.loadRules());
  private readonly subscriptionRevision = signal(0);
  protected readonly subscriptions = remoteContent(
    this.subscriptionRevision,
    () => this.subscriptionsApi.lister(),
  );
  protected readonly subscriptionChannels = Object.keys(notificationChannels) as NotificationChannel[];
  protected readonly channelLabels = notificationChannels;
  protected readonly ruleCity = signal('');
  protected readonly ruleState = signal('');
  protected readonly filteredRules = computed(() => (this.rules.state().value ?? []).filter((rule) =>
    (!this.ruleCity() || String(rule.localisationId) === this.ruleCity()) &&
    (!this.ruleState() || String(rule.active) === this.ruleState()),
  ));
  protected readonly ruleCities = computed(() => {
    const unique = new Map<string, string>();
    for (const rule of this.rules.state().value ?? []) unique.set(String(rule.localisationId), rule.cityName);
    return [...unique].map(([id, name]) => ({ id, name }));
  });

  private readonly notificationsApi = inject(NotificationsApi);
  private readonly session = inject(SESSION).current;
  private readonly notificationRevision = signal(0);
  private readonly notificationRequest = computed(() => {
    const session = this.session();
    return { accountId: session.role === 'visitor' ? null : session.accountId, revision: this.notificationRevision() };
  });
  protected readonly notifications = remoteContent(this.notificationRequest, (request) => {
    if (!request.accountId) return of({ items: [] as NotificationApi[], totalNonLues: 0 });
    return forkJoin({
      items: this.notificationsApi.lister(),
      compteur: this.notificationsApi.compterNonLues(),
    }).pipe(map(({ items, compteur }) => ({ items, totalNonLues: compteur.nombre })));
  });
  protected readonly write = new FormAction();
  protected readonly subscriptionWrite = new FormAction();
  protected readonly notificationWrite = new FormAction();
  protected readonly editing = signal<AlertRuleView | null>(null);
  protected readonly editorOpen = signal(false);
  protected readonly noticeRead = signal('');
  protected readonly filteredNotices = computed(() =>
    (this.notifications.state().value?.items ?? []).filter((notice) =>
      !this.noticeRead() || String(notice.lue) === this.noticeRead(),
    ),
  );

  constructor(
    private readonly rulesApi: AlertRulesApi,
    private readonly subscriptionsApi: SubscriptionsApi,
  ) {}

  private loadRules() {
    return this.rulesApi.lister().pipe(
      switchMap((rows) => rows.length === 0
        ? of([] as AlertRuleView[])
        : forkJoin(rows.map((rule) => this.cityCatalog.find(String(rule.localisationId)).pipe(
          catchError(() => of(undefined)),
          map((city) => ({
            ...rule,
            cityName: city?.name ?? localRuleCityFixtures.find((item) => Number(item.id) === rule.localisationId)?.name ?? `Ville ${rule.localisationId}`,
          })),
        )))),
    );
  }

  protected refreshRules(): void {
    this.ruleRevision.update((value) => value + 1);
  }

  protected subscriptionFor(ruleId: string, canal: NotificationChannel): AlertSubscriptionDto | undefined {
    return this.subscriptions.state().value?.find(
      (subscription) => subscription.regleId === ruleId && subscription.canal === canal,
    );
  }

  protected changerAbonnement(ruleId: string, canal: NotificationChannel): void {
    this.subscriptionWrite.error.set('');
    this.subscriptionWrite.done.set(false);
    const current = this.subscriptionFor(ruleId, canal);
    const operation = current
      ? this.subscriptionsApi.retirer(current.id)
      : this.subscriptionsApi.ajouter(ruleId, canal);
    this.subscriptionWrite.run<unknown>(operation, () => {
      this.subscriptionRevision.update((value) => value + 1);
    });
  }

  protected actualiserNotifications(): void {
    this.notificationRevision.update((value) => value + 1);
  }

  protected searchCity(value: string): void {
    this.cityQuery.set(value);
    if (value.trim() !== this.selectedCity()?.name) this.selectedCity.set(null);
  }

  protected chooseCity(city: City): void {
    this.selectedCity.set(city);
    this.cityQuery.set(city.name);
  }

  protected changeMetric(value: string): void {
    if (Object.hasOwn(alertMetrics, value)) this.selectedMetric.set(value as AlertMetric);
  }

  protected open(modal: Modal, trigger: HTMLElement, rule?: AlertRuleView): void {
    this.write.error.set('');
    this.write.done.set(false);
    this.editing.set(rule ?? null);
    this.editorOpen.set(true);
    this.selectedMetric.set(rule?.mesure ?? 'TEMPERATURE');
    this.selectedCity.set(null);
    this.cityQuery.set(rule?.cityName ?? '');
    modal.show(trigger);
  }

  protected closeEditor(): void {
    this.editorOpen.set(false);
    this.editing.set(null);
  }

  protected save(event: SubmitEvent, modal: Modal): void {
    const form = formValues(event);
    const existing = this.editing();
    const query = this.normalizeCityName(this.cityQuery());
    const exactMatches = this.cityResults().filter((city) => this.normalizeCityName(city.name) === query);
    const selectedCity = this.selectedCity() ?? (exactMatches.length === 1 ? exactMatches[0] : null);
    const unchangedExistingCity = existing && this.cityQuery().trim() === existing.cityName;
    const cityId = selectedCity?.id ?? (unchangedExistingCity ? String(existing.localisationId) : '');
    const localisationId = Number(cityId);
    const seuilText = String(form.get('threshold') ?? '').trim();
    const seuil = Number(seuilText);
    const operateur = String(form.get('operator')) as AlertOperator;

    if (!Number.isSafeInteger(localisationId) || localisationId <= 0) {
      this.write.error.set(selectedCity
        ? 'La ville choisie n’a pas d’identifiant numérique valide. Recherchez-la à nouveau dans le catalogue.'
        : exactMatches.length > 1
          ? 'Plusieurs villes portent ce nom. Cliquez sur la bonne ville dans les résultats.'
          : 'Cliquez sur la ville dans les résultats de recherche avant d’enregistrer.');
      return;
    }
    if (!seuilText || !Number.isFinite(seuil)) {
      this.write.error.set('Saisissez un seuil numérique valide.');
      return;
    }
    if (this.selectedMetric() !== 'TEMPERATURE' && seuil < 0) {
      this.write.error.set('Le seuil doit être positif ou nul pour cette mesure.');
      return;
    }
    if (this.selectedMetric() === 'PROBABILITE_PLUIE' && seuil > 100) {
      this.write.error.set('La probabilité doit être comprise entre 0 et 100 %.');
      return;
    }

    const request = {
      localisationId,
      mesure: this.selectedMetric(),
      operateur,
      seuil,
      active: existing?.active ?? true,
    };
    const operation = existing
      ? this.rulesApi.modifier(existing.id, request)
      : this.rulesApi.creer(request);

    this.write.run(operation, () => {
      modal.close();
      this.editing.set(null);
      this.editorOpen.set(false);
      this.refreshRules();
    });
  }

  protected toggle(rule: AlertRuleView): void {
    this.write.run(this.rulesApi.changerActivation(rule.id, !rule.active), () => this.refreshRules());
  }

  protected deleteRule(rule: AlertRuleView): void {
    if (!window.confirm(`Supprimer la règle « ${this.description(rule)} » pour ${rule.cityName} ?`)) return;
    this.write.run(this.rulesApi.supprimer(rule.id), () => {
      this.refreshRules();
      this.subscriptionRevision.update((value) => value + 1);
    });
  }

  protected description(rule: AlertRuleView): string {
    const metric = alertMetrics[rule.mesure];
    return `${metric.label} ${alertOperators[rule.operateur]} ${this.formatNumber(rule.seuil)} ${metric.unit}`;
  }

  protected notificationTitle(type: string): string {
    const titles: Record<string, string> = {
      FAVORI_AJOUTE: 'Ville ajoutée aux favoris',
      RESERVE_EAU_BASSE: 'Réserve d’eau faible',
      RESTRICTION_IRRIGATION: 'Restriction d’irrigation',
      BILAN_IRRIGATION_CALCULE: 'Bilan d’irrigation disponible',
      ALERTE_AQI: 'Seuil de qualité de l’air atteint',
      ALERTE_UV: 'Seuil UV atteint',
      ALERTE_TEMPERATURE: 'Seuil de température atteint',
      ALERTE_PROBABILITE_PLUIE: 'Seuil de probabilité de pluie atteint',
    };
    return titles[type] ?? 'Notification SkyCast';
  }

  protected notificationMessage(notice: NotificationApi): string {
    if (!notice.type.startsWith('ALERTE_')) return notice.message;
    const ruleId = notice.referenceId.match(/^(?:forecast|aq):([^:]+):/)?.[1];
    const rule = this.rules.state().value?.find((candidate) => candidate.id === ruleId);
    if (!rule) return notice.message;

    const numericValue = notice.message.match(/:\s*(-?\d+(?:[.,]\d+)?)/)?.[1];
    if (!numericValue) return notice.message;
    const metric = alertMetrics[rule.mesure];
    const reminder = notice.message.startsWith('Rappel :') ? 'Rappel : ' : '';
    const symbol: Record<AlertOperator, string> = {
      SUPERIEUR: '>',
      SUPERIEUR_OU_EGAL: '≥',
      INFERIEUR: '<',
      INFERIEUR_OU_EGAL: '≤',
    };
    return `${reminder}${rule.cityName} : ${metric.label.toLocaleLowerCase('fr')} ${numericValue.replace(',', '.')} ${metric.unit} (votre condition ${symbol[rule.operateur]} ${this.formatNumber(rule.seuil)} ${metric.unit} est atteinte).`;
  }

  protected marquerNotificationCommeLue(id: string): void {
    this.notificationWrite.run(
      this.notificationsApi.marquerCommeLue(id).pipe(catchError((error: unknown) => {
        const message = error instanceof HttpErrorResponse
          ? toApiError(error).message
          : 'Impossible de marquer cette notification comme lue.';
        return throwError(() => new Error(message));
      })),
      () => this.actualiserNotifications(),
    );
  }

  private formatNumber(value: number): string {
    return new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 4 }).format(value);
  }

  private normalizeCityName(value: string): string {
    return value.trim().normalize('NFD').replace(/\p{Diacritic}/gu, '').toLocaleLowerCase('fr');
  }
}

@Component({
  imports: [AlertsPanel],
  template: `@if (session().role === 'user') { <app-alerts-panel /> }`,
})
export class AlertsPage {
  protected readonly session = inject(SESSION).current;
}
