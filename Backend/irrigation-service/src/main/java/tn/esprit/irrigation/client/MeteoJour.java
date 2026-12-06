package tn.esprit.irrigation.client;

import java.time.LocalDate;

public record MeteoJour(LocalDate date, Double et0Mm, Double pluieMm) {}
