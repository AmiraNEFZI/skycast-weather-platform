/**
 * DTOs TypeScript correspondant au contrat REST de MS1 (location-service).
 * Les noms de champs suivent exactement le JSON renvoyé par l'API.
 */

/** Réponse ville publique (CityResponse). `id` est l'identifiant projet numérique, `villeId` le slug legacy. */
export interface CityDto {
  id: number;
  villeId: string;
  name: string;
  latitude: number;
  longitude: number;
  countryId: number;
  countryCode: string;
  country: string;
  timezoneId: number;
  timezone: string;
  openMeteoId: number | null;
}

export interface NearbyCityDto {
  city: CityDto;
  distanceKm: number;
}

export interface CountryDto {
  id: number;
  name: string;
  isoCode: string | null;
}

export interface TimezoneDto {
  id: number;
  name: string;
  ianaName: string;
}

export interface LocationPage<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface CityRequestDto {
  name: string;
  latitude: number;
  longitude: number;
  countryId: number;
  timezoneId: number;
  openMeteoId?: number | null;
  villeId?: string;
}

export interface CountryRequestDto {
  name: string;
  isoCode?: string;
}

export interface TimezoneRequestDto {
  name: string;
  ianaName: string;
}

export interface GeocodingResultDto {
  openMeteoId: number | null;
  name: string;
  admin1: string | null;
  country: string | null;
  countryCode: string | null;
  timezone: string | null;
  latitude: number;
  longitude: number;
}

export interface CityValidationRequestDto {
  name?: string;
  latitude?: number;
  longitude?: number;
  countryId?: number;
  timezoneId?: number;
  openMeteoId?: number | null;
  villeId?: string;
}

export interface ValidationResultDto {
  index: number;
  valid: boolean;
  errors: string[];
}

export interface DuplicateDetectionRequestDto {
  name?: string;
  countryId?: number;
  latitude?: number;
  longitude?: number;
  openMeteoId?: number | null;
}

export interface DuplicateGroupDto {
  reason: string;
  cities: CityDto[];
}

/** Sous-ensemble de la restriction MS2 renvoyé par MS1 (`GET /cities/{cityId}/restrictions`). */
export interface RestrictionDto {
  id: number;
  villeId: string;
  dateDebut: string;
  dateFin: string;
  motif: string;
  creePar?: string;
  statut: string;
}
