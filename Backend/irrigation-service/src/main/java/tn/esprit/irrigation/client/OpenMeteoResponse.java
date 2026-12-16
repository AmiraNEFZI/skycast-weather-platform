package tn.esprit.irrigation.client;

import java.util.List;

public record OpenMeteoResponse(Daily daily) {
    public record Daily(List<String> time,
                        List<Double> et0_fao_evapotranspiration,
                        List<Double> precipitation_sum) {}
}
