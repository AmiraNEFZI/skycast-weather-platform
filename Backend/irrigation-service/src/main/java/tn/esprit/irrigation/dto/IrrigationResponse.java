package tn.esprit.irrigation.dto;

import java.time.LocalDate;

public record IrrigationResponse(
        Long id,
        Long parcelleId,
        LocalDate dateIrrigation,
        Double dureeH,
        Double volumeM3,
        Double quantiteMm
) {}
