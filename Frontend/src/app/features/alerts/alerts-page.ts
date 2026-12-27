import { DatePipe } from '@angular/common';
import { Component, computed, ElementRef, HostListener, inject, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { catchError, distinctUntilChanged, forkJoin, map, of, switchMap, tap, throwError } from 'rxjs';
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
    .notification-count { display: inline-grid; min-width: 1.08rem; height: 1.08rem; place-items: center; margin-inline-start: .08rem; padding: 0 .23rem; border-radius: 999px; color: #fff; background: #b4233a; font-size: .68rem; font-weight: 750; line-height: 1; font-variant-numeric: tabular-nums; }
    .rules-view { display: grid; gap: 1rem; }
    .rule-card, .notice-preview { border: 1px solid var(--line); border-radius: .8rem; padding: .9rem 1rem; background: var(--surface); transition: border-color .18s ease, box-shadow .18s ease, background-color .18s ease; }
    .rule-card:hover, .notice-preview:hover { border-color: color-mix(in srgb, var(--accent) 48%, var(--line)); box-shadow: 0 5px 18px rgb(20 36 69 / 6%); }
    .rule-card { background: color-mix(in srgb, var(--accent-soft) 12%, var(--surface)); }
    .rule-card + .rule-card { margin-top: .65rem; }
    .rule-heading { display: grid; grid-template-columns: minmax(0, 1fr) auto; gap: .55rem 1rem; align-items: center; }
    .rule-description { margin: .25rem 0 0; }
    .rule-actions { margin-top: .8rem; gap: .45rem; }
    .action-button { gap: .38rem; padding: .38rem .62rem; font-size: .86rem; line-height: 1.25; transition: transform .15s ease, background-color .15s ease, border-color .15s ease; }
    .action-button:hover:not(:disabled), .notice-read-button:hover:not(:disabled) { transform: translateY(-1px); }
    .action-icon { width: 1rem; height: 1rem; flex: none; }
    .action-activate { color: var(--accent-text); background: var(--accent-soft); border-color: transparent; }
    .destructive:not(:disabled) { color: var(--danger); background: color-mix(in srgb, var(--danger) 6%, var(--surface)); }
    .rule-inactive { color: var(--muted); background: var(--background); }
    .city-results { display: grid; gap: .35rem; margin-top: .4rem; }
    .filter-control { display: grid; gap: .25rem; min-width: 9rem; }
    .filter-label { color: var(--text); }
    .filter-dropdown { position: relative; min-width: 9rem; }
    .filter-dropdown > summary { display: flex; align-items: center; justify-content: space-between; gap: 1rem; min-height: 2.65rem; padding: .48rem .75rem; border: 1px solid var(--line); border-radius: .65rem; color: var(--text); background: color-mix(in srgb, var(--accent-soft) 36%, var(--surface)); font-weight: 550; cursor: pointer; list-style: none; transition: border-color .16s ease, box-shadow .16s ease, background-color .16s ease; }
    .filter-dropdown > summary::-webkit-details-marker { display: none; }
    .filter-dropdown > summary:hover, .filter-dropdown[open] > summary { border-color: var(--accent); }
    .filter-dropdown > summary:focus-visible { outline: 3px solid var(--focus); outline-offset: 3px; }
    .filter-dropdown > summary > span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .filter-dropdown > summary svg { width: 1rem; height: 1rem; flex: none; fill: none; stroke: var(--muted); stroke-width: 1.7; stroke-linecap: round; stroke-linejoin: round; transition: transform .16s ease; }
    .filter-dropdown[open] > summary svg { transform: rotate(180deg); }
    .filter-menu { position: absolute; z-index: 5; top: calc(100% + .35rem); left: 0; display: grid; gap: .15rem; width: max-content; min-width: 100%; max-height: 15rem; overflow-y: auto; padding: .3rem; border: 1px solid var(--line); border-radius: .7rem; background: var(--surface); box-shadow: 0 10px 28px rgb(20 36 69 / 16%); }
    .filter-menu button { display: flex; align-items: center; width: 100%; padding: .48rem .6rem; border: 0; border-radius: .45rem; color: var(--text); background: transparent; text-align: start; white-space: nowrap; cursor: pointer; }
    .filter-menu button:hover, .filter-menu button:focus-visible { background: var(--accent-soft); }
    .filter-menu button.filter-option-selected { color: var(--accent-text); background: var(--accent-soft); font-weight: 650; }
    .channel-options { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 14rem), 1fr)); gap: .6rem; margin-top: .55rem; }
    .channel-toggle { display: grid; grid-template-columns: 1.25rem minmax(0, 1fr) auto; align-items: center; gap: .6rem; width: 100%; min-height: 3.35rem; padding: .58rem .72rem; border: 1px solid var(--line); border-radius: .75rem; color: var(--text); background: var(--surface); text-align: start; cursor: pointer; transition: border-color .16s ease, background-color .16s ease, transform .16s ease; }
    .channel-toggle:hover:not(:disabled) { border-color: var(--accent); transform: translateY(-1px); }
    .channel-toggle:disabled { cursor: wait; opacity: .65; }
    .channel-toggle-enabled { border-color: color-mix(in srgb, var(--accent) 65%, var(--line)); background: color-mix(in srgb, var(--accent-soft) 42%, var(--surface)); }
    .channel-icon { width: 1.15rem; height: 1.15rem; color: var(--muted); }
    .channel-toggle-enabled .channel-icon { color: var(--accent-text); }
    .channel-toggle-copy { display: grid; gap: .04rem; }
    .channel-toggle-copy strong { font-size: .9rem; line-height: 1.25; }
    .channel-toggle-copy small { color: var(--muted); font-size: .74rem; line-height: 1.2; }
    .channel-switch { display: inline-flex; align-items: center; width: 2rem; height: 1.15rem; padding: .14rem; border-radius: 999px; background: var(--line); transition: background-color .16s ease; }
    .channel-switch > span { width: .87rem; height: .87rem; border-radius: 50%; background: var(--surface); box-shadow: 0 1px 3px rgb(0 0 0 / 18%); transition: transform .16s ease; }
    .channel-switch-on { background: var(--accent); }
    .channel-switch-on > span { transform: translateX(.85rem); }
    .notice-title { margin: 0; }
    .notice-list { display: grid; gap: .65rem; }
    .notice-preview { border-inline-start: 3px solid var(--line); padding: .8rem .95rem; }
    .notice-preview.notice-unread { border-inline-start-color: var(--accent); background: color-mix(in srgb, var(--accent-soft) 24%, var(--surface)); }
    .notice-heading { align-items: flex-start; }
    .notice-meta { display: inline-flex; flex-wrap: wrap; justify-content: flex-end; align-items: center; gap: .4rem .55rem; color: var(--muted); font-size: .78rem; line-height: 1.35; font-variant-numeric: tabular-nums; }
    .notice-status { display: inline-flex; align-items: center; gap: .32rem; padding: .15rem .45rem; border-radius: 999px; background: var(--background); font-weight: 600; }
    .notice-status-unread { color: var(--accent-text); background: var(--accent-soft); }
    .notice-status-dot { width: .4rem; height: .4rem; border-radius: 50%; background: currentColor; }
    .notice-message { margin: .4rem 0 .55rem; line-height: 1.45; }
    .notice-read-button, .notice-read-complete { display: inline-flex; flex: 0 0 1.8rem; align-items: center; justify-content: center; width: 1.8rem; height: 1.8rem; box-sizing: border-box; padding: 0; border-radius: 50%; }
    .notice-read-complete { color: var(--accent-text); background: var(--accent-soft); }
    .icon-button { width: 2.35rem; height: 2.35rem; padding: .45rem; border-radius: 50%; }
    .refresh-icon { width: 1.2rem; height: 1.2rem; }
    .refresh-icon.refreshing { animation: notification-refresh-spin .85s linear infinite; }
    @keyframes notification-refresh-spin { to { transform: rotate(360deg); } }
    @media (max-width: 40rem) {
      .rule-heading { grid-template-columns: minmax(0, 1fr); }
      .notice-heading { align-items: flex-start; }
      .notice-meta { justify-content: flex-start; }
      .rule-actions { gap: .4rem; }
      .action-button { padding: .36rem .5rem; font-size: .82rem; }
    }
  `,
})
export class AlertsPanel {
  private readonly hostElement = inject(ElementRef<HTMLElement>);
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
  private readonly ruleActivationOverrides = signal<Record<string, boolean>>({});
  protected readonly rules = remoteContent(this.ruleRevision, () => this.loadRules());
  private readonly subscriptionRevision = signal(0);
  private readonly subscriptionActivationOverrides = signal<Record<string, boolean>>({});
  protected readonly subscriptions = remoteContent(
    this.subscriptionRevision,
    () => this.subscriptionsApi.lister().pipe(
      tap(() => this.subscriptionActivationOverrides.set({})),
    ),
  );
  protected readonly subscriptionChannels = Object.keys(notificationChannels) as NotificationChannel[];
  protected readonly channelLabels = notificationChannels;
  protected readonly ruleCity = signal('');
  protected readonly ruleState = signal('');
  protected readonly displayRules = computed(() =>
    (this.rules.state().value ?? []).map((rule) => ({
      ...rule,
      active: this.ruleActivationOverrides()[rule.id] ?? rule.active,
    })),
  );
  protected readonly filteredRules = computed(() => this.displayRules().filter((rule) =>
    (!this.ruleCity() || String(rule.localisationId) === this.ruleCity()) &&
    (!this.ruleState() || String(rule.active) === this.ruleState()),
  ));
  protected readonly ruleCities = computed(() => {
    const unique = new Map<string, string>();
    for (const rule of this.rules.state().value ?? []) unique.set(String(rule.localisationId), rule.cityName);
    return [...unique].map(([id, name]) => ({ id, name }));
  });
  protected ruleCityLabel(): string {
    return this.ruleCities().find((city) => city.id === this.ruleCity())?.name ?? 'Toutes les villes';
  }

  private readonly notificationsApi = inject(NotificationsApi);
  private readonly session = inject(SESSION).current;
  private readonly notificationRevision = signal(0);
  protected readonly notificationSnapshot = signal<{
    items: NotificationApi[];
    totalNonLues: number;
  } | null>(null);
  private readonly notificationRequest = computed(() => {
    const session = this.session();
    return { accountId: session.role === 'visitor' ? null : session.accountId, revision: this.notificationRevision() };
  });
  protected readonly notifications = remoteContent(this.notificationRequest, (request) => {
    const response = !request.accountId
      ? of({ items: [] as NotificationApi[], totalNonLues: 0 })
      : forkJoin({
        items: this.notificationsApi.lister(),
        compteur: this.notificationsApi.compterNonLues(),
      }).pipe(map(({ items, compteur }) => ({ items, totalNonLues: compteur.nombre })));
    return response.pipe(tap((value) => this.notificationSnapshot.set(value)));
  });
  protected readonly write = new FormAction();
  protected readonly subscriptionWrite = new FormAction();
  protected readonly subscriptionAnnouncement = signal('');
  protected readonly notificationWrite = new FormAction();
  protected readonly toggleAnnouncement = signal('');
  protected readonly editing = signal<AlertRuleView | null>(null);
  protected readonly editorOpen = signal(false);
  protected readonly noticeRead = signal('');
  protected readonly filteredNotices = computed(() =>
    (this.notificationSnapshot()?.items ?? []).filter((notice) =>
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
      tap(() => this.ruleActivationOverrides.set({})),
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

  protected abonnementActif(ruleId: string, canal: NotificationChannel): boolean {
    return this.subscriptionActivationOverrides()[`${ruleId}:${canal}`]
      ?? this.subscriptionFor(ruleId, canal)?.active
      ?? false;
  }

  protected changerAbonnement(ruleId: string, canal: NotificationChannel): void {
    this.subscriptionWrite.error.set('');
    this.subscriptionWrite.done.set(false);
    this.subscriptionAnnouncement.set('');
    const active = !this.abonnementActif(ruleId, canal);
    const operation = this.subscriptionsApi.changerEtat(
      ruleId,
      canal,
      active,
    );
    this.subscriptionWrite.run(operation, () => {
      this.subscriptionActivationOverrides.update((overrides) => ({
        ...overrides,
        [`${ruleId}:${canal}`]: active,
      }));
      this.subscriptionWrite.done.set(false);
      this.subscriptionAnnouncement.set(
        `${this.channelLabels[canal]} ${active ? 'activé' : 'désactivé'}.`,
      );
    });
  }

  protected actualiserNotifications(): void {
    this.notificationRevision.update((value) => value + 1);
  }

  protected chooseRuleCity(value: string, event: MouseEvent): void {
    this.ruleCity.set(value);
    this.closeFilterDropdown(event);
  }

  protected chooseRuleState(value: string, event: MouseEvent): void {
    this.ruleState.set(value);
    this.closeFilterDropdown(event);
  }

  protected chooseNoticeRead(value: string, event: MouseEvent): void {
    this.noticeRead.set(value);
    this.closeFilterDropdown(event);
  }

  private closeFilterDropdown(event: MouseEvent): void {
    (event.currentTarget as HTMLElement).closest('details')?.removeAttribute('open');
  }

  @HostListener('document:click', ['$event'])
  protected closeOtherFilterDropdowns(event: MouseEvent): void {
    const target = event.target;
    const current = target instanceof Element
      ? target.closest('.filter-dropdown')
      : null;

    const root = this.hostElement.nativeElement as HTMLElement;
    root.querySelectorAll('.filter-dropdown[open]')
      .forEach((dropdown) => {
        if (dropdown !== current) dropdown.removeAttribute('open');
      });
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
    const active = !rule.active;
    this.toggleAnnouncement.set('');
    this.write.run(this.rulesApi.changerActivation(rule.id, active), () => {
      this.ruleActivationOverrides.update((overrides) => ({
        ...overrides,
        [rule.id]: active,
      }));
      // Activation updates the visible row in place; avoid the generic save banner
      // and full-list reload that previously caused the page to jump.
      this.write.done.set(false);
      this.toggleAnnouncement.set(active ? 'Règle activée.' : 'Règle désactivée.');
    });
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
    const before = this.notificationSnapshot();
    const notice = before?.items.find((item) => item.id === id);
    if (!before || !notice || notice.lue) return;

    // Mise à jour immédiate de l’interface; on revient à l’état précédent si l’API échoue.
    this.notificationSnapshot.set({
      items: before.items.map((item) => item.id === id ? { ...item, lue: true } : item),
      totalNonLues: Math.max(0, before.totalNonLues - 1),
    });
    this.notificationWrite.run(
      this.notificationsApi.marquerCommeLue(id).pipe(catchError((error: unknown) => {
        this.notificationSnapshot.set(before);
        const message = error instanceof HttpErrorResponse
          ? toApiError(error).message
          : 'Impossible de marquer cette notification comme lue.';
        return throwError(() => new Error(message));
      })),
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
