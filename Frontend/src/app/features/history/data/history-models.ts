export type SourceDonnees = 'MANUEL' | 'OPEN_METEO' | 'MS3';
export type StatutImport = 'SUCCESS' | 'PARTIAL' | 'FAILED';
export type Granularite = 'DAY' | 'WEEK' | 'MONTH';

export interface PageResponse<T> {
  readonly content: readonly T[];
  readonly totalElements: number;
  readonly totalPages: number;
  readonly number: number;
  readonly size: number;
  readonly first: boolean;
  readonly last: boolean;
}

export interface ObservationDto {
  readonly id: number;
  readonly villeId: string;
  readonly villeNom: string | null;
  readonly dateObservation: string;
  readonly tempMin: number | null;
  readonly tempMax: number | null;
  readonly tempMoy: number | null;
  readonly precipitationMm: number | null;
  readonly ventMaxKmh: number | null;
  readonly humiditePct: number | null;
  readonly source: SourceDonnees;
  readonly createdAt: string;
  readonly updatedAt: string;
}

export interface ObservationRequest {
  readonly villeId: string;
  readonly villeNom: string | null;
  readonly dateObservation: string;
  readonly tempMin: number | null;
  readonly tempMax: number | null;
  readonly tempMoy: number | null;
  readonly precipitationMm: number | null;
  readonly ventMaxKmh: number | null;
  readonly humiditePct: number | null;
  readonly source: SourceDonnees;
}

export interface JourRemarquable {
  readonly date: string;
  readonly temperature: number;
  readonly description: string;
}

export interface StatistiquesDto {
  readonly villeId: string;
  readonly villeNom: string | null;
  readonly dateDebut: string;
  readonly dateFin: string;
  readonly tempMinAbsolue: number | null;
  readonly tempMaxAbsolue: number | null;
  readonly tempMoyenne: number | null;
  readonly ecartTypeTemp: number | null;
  readonly totalPluieMm: number | null;
  readonly nbJoursPluie: number | null;
  readonly ventMaxAbsolu: number | null;
  readonly jourPlusChaud: JourRemarquable | null;
  readonly jourPlusFroid: JourRemarquable | null;
  readonly nbObservations: number;
}

export interface PointEvolution {
  readonly label: string;
  readonly dateDebut: string;
  readonly dateFin: string;
  readonly tempMoyenne: number | null;
  readonly precipitationTotale: number | null;
  readonly ventMaxMoyen: number | null;
  readonly nbObservations: number;
}

export interface EvolutionDto {
  readonly villeId: string;
  readonly villeNom: string | null;
  readonly dateDebut: string;
  readonly dateFin: string;
  readonly granularite: Granularite;
  readonly serie: readonly PointEvolution[];
}

export interface MoisClimatologie {
  readonly mois: number;
  readonly libelle: string;
  readonly nbObservations: number;
  readonly nbAnneesObservees: number;
  readonly tempMinMoyenne: number | null;
  readonly tempMaxMoyenne: number | null;
  readonly tempMoyenne: number | null;
  readonly precipitationMoyenneMm: number | null;
  readonly nbJoursPluieMoyen: number | null;
  readonly ventMaxMoyenKmh: number | null;
  readonly humiditeMoyennePct: number | null;
}

export interface ClimatologieMensuelleDto {
  readonly villeId: string;
  readonly villeNom: string | null;
  readonly dateDebut: string;
  readonly dateFin: string;
  readonly nbAnnees: number;
  readonly nbObservations: number;
  readonly moisPlusChaud: string | null;
  readonly moisPlusFroid: string | null;
  readonly moisPlusPluvieux: string | null;
  readonly moisPlusSec: string | null;
  readonly mois: readonly MoisClimatologie[];
}

export interface JourRecord {
  readonly date: string;
  readonly valeur: number;
}

export interface RecordsClimatiquesDto {
  readonly villeId: string;
  readonly villeNom: string | null;
  readonly dateDebut: string;
  readonly dateFin: string;
  readonly nbObservations: number;
  readonly tempMaxRecord: JourRecord | null;
  readonly tempMinRecord: JourRecord | null;
  readonly pluieMaxRecord: JourRecord | null;
  readonly ventMaxRecord: JourRecord | null;
  readonly humiditeMaxRecord: JourRecord | null;
}

export interface IndicateursClimatiquesDto {
  readonly villeId: string;
  readonly villeNom: string | null;
  readonly dateDebut: string;
  readonly dateFin: string;
  readonly nbObservations: number;
  readonly joursEte: number;
  readonly joursChauds: number;
  readonly joursTresChauds: number;
  readonly nuitsTropicales: number;
  readonly joursGel: number;
  readonly joursPluvieux: number;
  readonly joursFortePluie: number;
  readonly joursSecs: number;
  readonly plusLongueSecheresseJours: number;
  readonly plusLonguePeriodePluvieuseJours: number;
  readonly plusLongueVagueChaleurJours: number;
  readonly degresJoursCroissanceBase10: number | null;
}

export interface VsCurrentDto {
  readonly villeId: string;
  readonly villeNom: string | null;
  readonly historique: {
    readonly description: string;
    readonly tempMoyenne: number | null;
    readonly tempMin: number | null;
    readonly tempMax: number | null;
    readonly nbAnneesDisponibles: number;
  };
  readonly current: {
    readonly source: string | null;
    readonly tempMoyenne: number | null;
    readonly tempMin: number | null;
    readonly tempMax: number | null;
    readonly messageIndisponibilite: string | null;
  };
  readonly ecart: {
    readonly ecartTempMoyenne: number | null;
    readonly tendance: string | null;
  } | null;
  readonly interpretation: string;
}

export interface PeriodeStats {
  readonly dateDebut: string;
  readonly dateFin: string;
  readonly tempMoyenne: number | null;
  readonly totalPluieMm: number | null;
  readonly ventMaxMoyen: number | null;
  readonly nbObservations: number;
}

export interface ComparaisonPeriodesDto {
  readonly villeId: string;
  readonly villeNom: string | null;
  readonly periodeA: PeriodeStats;
  readonly periodeB: PeriodeStats;
  readonly ecarts: {
    readonly ecartTempAbsolu: number | null;
    readonly ecartTempPourcent: number | null;
    readonly ecartPluieAbsolu: number | null;
    readonly ecartPluiePourcent: number | null;
    readonly interpretation: string | null;
  };
}

export interface ImportRequest {
  readonly villeId: string;
  readonly dateDebut: string;
  readonly dateFin: string;
}

export interface ImportResponse {
  readonly importLogId: number;
  readonly villeId: string;
  readonly villeNom: string | null;
  readonly nbLignesImportees: number;
  readonly statut: StatutImport;
  readonly message: string;
  readonly importeA: string | null;
}

export interface ImportLogDto {
  readonly id: number;
  readonly villeId: string;
  readonly dateDebut: string;
  readonly dateFin: string;
  readonly nbLignes: number;
  readonly statut: StatutImport;
  readonly message: string | null;
  readonly createdAt: string | null;
}

export interface DeleteCityHistoryResponse {
  readonly villeId: string;
  readonly nbSupprimees: number;
}
