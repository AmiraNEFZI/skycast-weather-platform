/**
 * Modèles TypeScript correspondant aux DTOs du backend irrigation-service.
 * Les champs correspondent EXACTEMENT au JSON renvoyé par l'API.
 */

// Types énumérés (correspondant aux enums Java)
export type TypeSol = 'SABLEUX' | 'LIMONEUX' | 'ARGILEUX';
export type ModeIrrigation = 'GOUTTE' | 'ASPERSION' | 'GRAVITAIRE';
export type StatutParcelle = 'ACTIVE' | 'TERMINEE';
export type Stade = 'INITIAL' | 'DEVELOPPEMENT' | 'MILIEU' | 'FIN';
export type Decision = 'PAS_BESOIN' | 'IRRIGUER' | 'ATTENDRE_PLUIE' | 'RESTREINT';
export type Prevision = 'DISPONIBLE' | 'INDISPONIBLE';
export type StatutRestriction = 'ACTIVE' | 'A_VENIR' | 'TERMINEE';

// Culture (GET /cultures)
export interface Culture {
  id: number;
  nom: string;
  kcInitial: number;
  kcMilieu: number;
  kcFin: number;
  dureeInitialeJ: number;
  dureeDevJ: number;
  dureeMilieuJ: number;
  dureeFinJ: number;
  profondeurRacinesM: number;
  fractionStress: number;
}

// Bilan (GET /parcelles/{id}/bilans)
export interface Bilan {
  id: number;
  parcelleId: number;
  dateBilan: string; // LocalDate → 'YYYY-MM-DD'
  stade: Stade;
  et0Mm: number;
  kc: number;
  etcMm: number;
  pluieMm: number;
  irrigationMm: number;
  drainageMm: number;
  reserveMm: number;
  tauxRemplissage: number; // 0-100
  autonomieJours: number;
}

// Parcelle (GET /parcelles)
export interface Parcelle {
  id: number;
  nom: string;
  villeId: string;
  latitude: number;
  longitude: number;
  cultureId: number;
  cultureNom: string;
  surfaceHa: number;
  dateSemis: string; // LocalDate → 'YYYY-MM-DD'
  typeSol: TypeSol;
  modeIrrigation: ModeIrrigation;
  debitPompeM3h: number;
  reserveUtileMm: number;
  seuilMm: number;
  statut: StatutParcelle;
  stade: Stade;
  jourCycle: number;
  dureeCycle: number;
  dernierBilan: Bilan | null;
}

// Parcelle Admin (GET /admin/parcelles) - inclut userId et proprietaireNom
export interface AdminParcelle extends Parcelle {
  userId: string;
  proprietaireNom: string | null; // Nom de l'agriculteur (peut être null)
}

// Restriction (GET /restrictions/actives?villeId=)
export interface Restriction {
  id: number;
  villeId: string;
  dateDebut: string; // LocalDate → 'YYYY-MM-DD'
  dateFin: string;
  motif: string;
  creePar: string;
  statut: StatutRestriction;
}

// Décision (GET /parcelles/{id}/decision)
export interface DecisionIrrigation {
  parcelleId: number;
  decision: Decision;
  reserveMm: number;
  seuilMm: number;
  tauxRemplissage: number;
  prevision: Prevision;
  probabilitePluie: number | null;
  besoinMm: number | null;
  volumeM3: number | null;
  dureeH: number | null;
  fenetre: string | null; // ex: "10h-16h"
  repartirSur2Jours: boolean;
  restriction: Restriction | null;
  message: string;
}

// Irrigation (GET/POST /parcelles/{id}/irrigations)
export interface Irrigation {
  id: number;
  parcelleId: number;
  dateIrrigation: string; // LocalDate → 'YYYY-MM-DD'
  dureeH: number;
  volumeM3: number;
  quantiteMm: number; // Quantité efficace calculée avec le rendement du mode d'irrigation
  priseEnCompte?: boolean; // Indique si l'irrigation est comptée dans les bilans (optionnel pour compatibilité mock)
  priseEnCompteLe?: string; // Date à laquelle l'irrigation sera prise en compte (optionnel)
}

// Rapport de campagne (GET /parcelles/{id}/rapport)
export interface RapportCampagne {
  parcelleId: number;
  nomParcelle: string;
  cultureNom: string;
  dateSemis: string;
  jourCycle: number;
  dureeCycle: number;
  stadeActuel: Stade;
  nbJoursBilan: number;
  totalEtcMm: number;
  totalPluieMm: number;
  totalIrrigationMm: number;
  totalDrainageMm: number;
  totalVolumeM3Irrigue: number;
  irrigationEnAttenteMm?: number; // Irrigation déclarée mais pas encore comptée (optionnel)
  volumeEnAttenteM3?: number; // Volume en attente (optionnel)
  joursSousSeuil: number;
  tauxMoyen: number; // 0-100
}

// Statistiques admin (GET /admin/stats)
export interface StatsAdmin {
  parcellesActives: number;
  villesConcernees: number;
  parcellesSousSeuil: number;
}

// Réponse paginée (pour GET /parcelles/{id}/bilans)
export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

// Requêtes (POST/PUT)
export interface ParcelleRequest {
  nom: string;
  villeId: string;
  villeNom: string; // Nom de la ville (pour affichage côté backend si nécessaire)
  latitude: number;
  longitude: number;
  cultureId: number;
  surfaceHa: number;
  dateSemis: string; // 'YYYY-MM-DD'
  typeSol: TypeSol;
  modeIrrigation: ModeIrrigation;
  debitPompeM3h: number;
}

export interface IrrigationRequest {
  dateIrrigation: string; // 'YYYY-MM-DD'
  dureeH: number;
}

export interface RestrictionRequest {
  villeId: string;
  villeNom?: string;
  dateDebut: string; // 'YYYY-MM-DD'
  dateFin: string;
  motif: string;
}
