import { computed, inject, Injectable, signal } from '@angular/core';
import { SESSION } from '../../../core/session/session-provider';
import { Language, PreferencesData } from './preferences';

/** Dictionnaire des pages de MS4 : texte français affiché → texte anglais. */
const ENGLISH: Readonly<Record<string, string>> = {
  // Page Favoris
  'Favoris et préférences': 'Favorites and preferences',
  'Mes favoris': 'My favorites',
  'Ajouter un favori': 'Add a favorite',
  'Vous n’avez aucun favori.': 'You have no favorites.',
  'Par défaut': 'Default',
  'Définir par défaut': 'Set as default',
  'Modifier l’alias': 'Edit alias',
  'Monter': 'Move up',
  'Descendre': 'Move down',
  'Supprimer': 'Delete',
  'Favoris mis à jour.': 'Favorites updated.',
  'Retirer {name} de vos favoris ?': 'Remove {name} from your favorites?',
  'Rechercher une ville': 'Search for a city',
  'Au moins 2 lettres, ex. Sfax': 'At least 2 letters, e.g. Sfax',
  'Recherche en cours…': 'Searching…',
  'Aucune ville à afficher. Recherchez une ville par son nom.': 'No city to show. Search for a city by name.',
  'La recherche de villes est indisponible.': 'City search is unavailable.',
  // Préférences
  'Préférences': 'Preferences',
  'Température': 'Temperature',
  'Vent': 'Wind',
  'Langue': 'Language',
  'Langue (favoris et préférences)': 'Language (favorites and preferences)',
  'Langue de cette page': 'Language of this page',
  'Français': 'French',
  'Anglais': 'English',
  'Thème': 'Theme',
  'Ciel Clair': 'Light Sky',
  'Enregistrer les préférences': 'Save preferences',
  'Réinitialiser': 'Reset',
  'Préférences mises à jour.': 'Preferences updated.',
  // Page admin Comptes
  'Comptes et préférences': 'Accounts and preferences',
  'Compte': 'Account',
  'Tous les comptes': 'All accounts',
  'Ville': 'City',
  'Toutes les villes': 'All cities',
  'La liste des villes de MS1 est indisponible.': 'The city list from MS1 is unavailable.',
  'Sélectionnez un compte pour consulter ses préférences.': 'Select an account to view its preferences.',
  'Favoris par compte': 'Favorites by account',
  'Modifier le favori': 'Edit favorite',
  'Modifier les préférences': 'Edit preferences',
  'Préférences · {name}': 'Preferences · {name}',
  'Supprimer le favori « {name} » ?': 'Delete the favorite “{name}”?',
  'Réinitialiser les préférences de {name} ?': 'Reset the preferences of {name}?',
  // Textes communs
  'Actions': 'Actions',
  'Annuler': 'Cancel',
  'Aucun élément pour ces filtres.': 'No items match these filters.',
  'Choisir…': 'Choose…',
  'Chargement…': 'Loading…',
  'Confirmer': 'Confirm',
  'Confirmer l’action': 'Confirm action',
  'Enregistrer': 'Save',
  'Faites défiler le tableau pour voir toutes les données.': 'Scroll the table to see all the data.',
  'Fermer': 'Close',
  'Le chargement a échoué.': 'Loading failed.',
  'Modification enregistrée.': 'Change saved.',
  'Non': 'No',
  'Oui': 'Yes',
  'Réessayer': 'Retry',
  // Messages d’erreur
  'Accès refusé.': 'Access denied.',
  'Cette ville est déjà dans les favoris.': 'This city is already in the favorites.',
  'Cette ville est déjà dans les favoris du compte.': 'This city is already in the account’s favorites.',
  'Cette ville est déjà dans vos favoris.': 'This city is already in your favorites.',
  'Cette ville n’existe pas dans MS1.': 'This city does not exist in MS1.',
  'Impossible de vérifier la ville : MS1 est indisponible.': 'Cannot check the city: MS1 is unavailable.',
  'L’accès à cette ressource est refusé.': 'Access to this resource is denied.',
  'L’action a échoué.': 'The action failed.',
  'Limite atteinte : 20 favoris au maximum.': 'Limit reached: 20 favorites maximum.',
  'Requête invalide.': 'Invalid request.',
  'Ressource introuvable.': 'Resource not found.',
  'Serveur injoignable. Vérifiez que la Gateway est démarrée.': 'Server unreachable. Check that the Gateway is running.',
  'Service momentanément indisponible.': 'Service temporarily unavailable.',
  'Session expirée : reconnectez-vous.': 'Session expired: please sign in again.',
  'Une session est requise.': 'You must be signed in.',
};

/** Textes qui contiennent une valeur variable. */
const ENGLISH_PATTERNS: readonly (readonly [RegExp, string])[] = [
  [/^Compte (\S+)$/, 'Account $1'],
  [/^Ville (\d+)$/, 'City $1'],
  [/^Erreur serveur \((\d+)\)\.$/, 'Server error ($1).'],
];

const ADMIN_KEY = 'skycast-ms4-admin-language';

/** Langue des pages de MS4 (Favoris et Comptes) ; les autres pages du site restent en français. */
@Injectable({ providedIn: 'root' })
export class Ms4Language {
  private readonly session = inject(SESSION);
  private readonly data = inject(PreferencesData);
  // L'admin n'a pas de préférences dans MS4 : son choix reste dans le navigateur.
  private readonly adminChoice = signal<Language>(readAdminChoice());

  readonly current = computed<Language>(() => this.session.current().role === 'admin'
    ? this.adminChoice() : this.data.current()?.language ?? 'fr');

  chooseForAdmin(value: string): void {
    const language = toLanguage(value);
    this.adminChoice.set(language);
    try { localStorage.setItem(ADMIN_KEY, language); } catch { /* stockage indisponible : choix gardé en mémoire */ }
  }

  /** Traduit un texte français ; un texte absent du dictionnaire est renvoyé tel quel. */
  text(french: string, values: Readonly<Record<string, string>> = {}): string {
    let result = french;
    if (this.current() === 'en') {
      const pattern = ENGLISH_PATTERNS.find(([expression]) => expression.test(french));
      result = ENGLISH[french] ?? (pattern ? french.replace(pattern[0], pattern[1]) : french);
    }
    return result.replace(/\{(\w+)\}/g, (match, key: string) => values[key] ?? match);
  }
}

export function toLanguage(value: unknown): Language {
  return value === 'en' ? 'en' : 'fr';
}

function readAdminChoice(): Language {
  try { return toLanguage(localStorage.getItem(ADMIN_KEY)); } catch { return 'fr'; }
}
