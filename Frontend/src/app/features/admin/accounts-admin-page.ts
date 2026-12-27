import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { catchError, map, of } from 'rxjs';
import { Ms4Language } from '../favorites/data/ms4-language';
import { PreferencesData } from '../favorites/data/preferences';
import { CatalogStore } from '../locations/data/city-catalog';
import { LocationApi } from '../locations/data/location-api';
import { AdminCityFilter } from './admin-city-filter';
import { AdminTable, AdminTableConfig, columns, yesNo } from './admin-table';

@Component({
  imports: [AdminCityFilter, AdminTable],
  host: { '[attr.lang]': 'language.current()' },
  template: `
    <h1 class="page-title">{{ t('Comptes et préférences') }}</h1>
    <div class="section-stack">
      <div class="form-buttons">
        <label>{{ t('Langue de cette page') }} <select #languageChoice class="field" (change)="language.chooseForAdmin(languageChoice.value)">
          <option value="fr" [selected]="language.current() === 'fr'">Français</option>
          <option value="en" [selected]="language.current() === 'en'">English</option>
        </select></label>
        <label>{{ t('Compte') }} <select #account class="field" (change)="owner.set(account.value)">
          <option value="">{{ t('Tous les comptes') }}</option>
          @for (choice of accounts(); track choice.value) { <option [value]="choice.value">{{ choice.label }}</option> }
        </select></label>
        @if (remote) {
          <label>{{ t('Ville') }} <select #cityFilter class="field" (change)="city.set(cityFilter.value)">
            <option value="">{{ t('Toutes les villes') }}</option>
            @for (choice of cities(); track choice.id) { <option [value]="choice.id">{{ choice.name }}</option> }
          </select></label>
        } @else {
          <app-admin-city-filter [(value)]="city" [all]="true" />
        }
      </div>
      @if (cities() === null) { <p class="error-text" role="alert">{{ t('La liste des villes de MS1 est indisponible.') }}</p> }
      <app-admin-table [config]="favorites()" />
      @if (preferences(); as config) { <app-admin-table [config]="config" /> }
      @else { <p class="muted">{{ t('Sélectionnez un compte pour consulter ses préférences.') }}</p> }
    </div>
  `,
})
export class AccountsAdminPage {
  private readonly data = inject(PreferencesData);
  protected readonly language = inject(Ms4Language);
  protected readonly remote = this.data.remote;
  // Mode Keycloak : villes de MS1 (les identifiants de démonstration sont différents) ; null = MS1 indisponible.
  protected readonly cities = this.remote
    ? toSignal(inject(LocationApi).listCities().pipe(
      map((page) => page.content.map((city) => ({ id: String(city.id), name: city.name }))),
      catchError(() => of(null)),
    ), { initialValue: [] })
    : inject(CatalogStore).publicCities;
  protected readonly accounts = computed(() =>
    this.data.accounts().map((account) => ({ ...account, label: this.t(account.label) })));
  protected readonly owner = signal('');
  protected readonly city = signal('');
  protected readonly favorites = computed<AdminTableConfig>(() => {
    const owner = this.owner();
    const filter = this.city();
    const accounts = this.accounts();
    const cities = this.cities() ?? [];
    const find = (id: string) => cities.find((city) => city.id === id);
    return {
      text: (french: string) => this.t(french),
      title: this.t('Favoris par compte'), createLabel: this.t('Ajouter un favori'), editLabel: this.t('Modifier le favori'),
      columns: columns(['account', this.t('Compte')], ['cityName', this.t('Ville')], ['alias', 'Alias'], ['isDefault', this.t('Par défaut')]),
      fields: [
        { key: 'owner', label: this.t('Compte'), choices: accounts, initial: owner, readonlyOnEdit: true },
        { key: 'cityId', label: this.t('Ville'), choices: cities.map((city) => ({ value: city.id, label: city.name })), initial: filter, readonlyOnEdit: this.data.remote },
        { key: 'alias', label: 'Alias', optional: true },
        // MS4 laisse chaque utilisateur choisir lui-même son favori par défaut.
        ...(this.data.remote ? [] : [{ key: 'isDefault', label: this.t('Définir par défaut'), choices: this.translated(yesNo), initial: false }]),
      ],
      load: () => this.data.adminList(owner, filter).pipe(map((rows) => rows.map((row) => ({
        id: row.id, label: `${row.cityName} · ${accounts.find((entry) => entry.value === row.owner)?.label}`,
        cells: { ...row, cityName: find(row.cityId)?.name ?? row.cityName, account: accounts.find((entry) => entry.value === row.owner)?.label },
      })))),
      save: (fields, row) => this.data.adminSaveFavorite({
        owner: fields['owner'], cityId: fields['cityId'], cityName: find(fields['cityId'])?.name ?? fields['cityId'],
        alias: fields['alias'].trim(), isDefault: fields['isDefault'] === 'true',
      }, row?.id),
      actions: [
        { label: this.t('Monter'), run: (row) => this.data.adminMoveFavorite(String(row.cells['owner']), row.id, -1) },
        { label: this.t('Descendre'), run: (row) => this.data.adminMoveFavorite(String(row.cells['owner']), row.id, 1) },
        {
          label: this.t('Supprimer'),
          confirmation: (row) => this.language.text('Supprimer le favori « {name} » ?', { name: row.label ?? row.id }),
          run: (row) => this.data.adminRemoveFavorite(String(row.cells['owner']), row.id),
        },
      ],
    };
  });

  protected readonly preferences = computed<AdminTableConfig | undefined>(() => {
    const owner = this.owner();
    const account = this.accounts().find((row) => row.value === owner);
    if (!account) return undefined;
    const temperatures = [{ value: 'C', label: 'Celsius' }, { value: 'F', label: 'Fahrenheit' }];
    const winds = [{ value: 'kmh', label: 'km/h' }, { value: 'ms', label: 'm/s' }, { value: 'mph', label: 'mph' }];
    const themes = [{ value: 'light', label: this.t('Ciel Clair') }, { value: 'dark', label: 'Horizon' }];
    const languages = this.translated([{ value: 'fr', label: 'Français' }, { value: 'en', label: 'Anglais' }]);
    return {
      text: (french: string) => this.t(french),
      title: this.language.text('Préférences · {name}', { name: account.label }), editLabel: this.t('Modifier les préférences'),
      columns: columns(
        ['temperatureLabel', this.t('Température')], ['windLabel', this.t('Vent')],
        ['themeLabel', this.t('Thème')], ['languageLabel', this.t('Langue')],
      ),
      fields: [
        { key: 'temperature', label: this.t('Température'), choices: temperatures },
        { key: 'wind', label: this.t('Vent'), choices: winds },
        { key: 'theme', label: this.t('Thème'), choices: themes },
        { key: 'language', label: this.t('Langue'), choices: languages },
      ],
      load: () => this.data.adminPreferences(owner).pipe(map((value) => [{ id: owner, cells: {
        ...value, languageLabel: languages.find((item) => item.value === value.language)?.label, temperatureLabel: temperatures.find((item) => item.value === value.temperature)?.label,
        windLabel: winds.find((item) => item.value === value.wind)?.label, themeLabel: themes.find((item) => item.value === value.theme)?.label,
      } }])),
      save: (fields) => this.data.adminSavePreferences(owner, {
        temperature: fields['temperature'] === 'F' ? 'F' : 'C',
        wind: fields['wind'] === 'mph' || fields['wind'] === 'ms' ? fields['wind'] : 'kmh',
        theme: fields['theme'] === 'dark' ? 'dark' : 'light', language: fields['language'] === 'en' ? 'en' : 'fr',
      }),
      actions: [{ label: this.t('Réinitialiser'),
        confirmation: () => this.language.text('Réinitialiser les préférences de {name} ?', { name: account.label }),
        run: () => this.data.adminSavePreferences(owner, null) }],
    };
  });

  protected t(french: string): string { return this.language.text(french); }

  private translated(choices: readonly { value: string; label: string }[]) {
    return choices.map((choice) => ({ ...choice, label: this.t(choice.label) }));
  }
}
