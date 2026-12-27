package tn.esprit.airqualityuvservice.service;

import org.springframework.stereotype.Service;
import tn.esprit.airqualityuvservice.client.OpenMeteoClient;
import tn.esprit.airqualityuvservice.client.dto.OpenMeteoHourlyResponse;
import tn.esprit.airqualityuvservice.mapper.HistoricalAirQualityMapper;
import tn.esprit.airqualityuvservice.model.ReleveAirQualityUV;
import tn.esprit.airqualityuvservice.repository.AirQualityRepository;

import java.util.List;

@Service
public class HistoricalAirQualityService {

    private final OpenMeteoClient openMeteoClient;
    private final HistoricalAirQualityMapper mapper;
    private final AirQualityRepository repository;

    public HistoricalAirQualityService(
            OpenMeteoClient openMeteoClient,
            HistoricalAirQualityMapper mapper,
            AirQualityRepository repository) {

        this.openMeteoClient = openMeteoClient;
        this.mapper = mapper;
        this.repository = repository;
    }


    public int importerHistorique(
            Long villeId,
            double latitude,
            double longitude) {

        // 1. Récupérer les tableaux horaires auprès d'Open-Meteo.
        OpenMeteoHourlyResponse response =
                openMeteoClient.getHourlyAirQuality(latitude, longitude);

        // 2. Transformer les tableaux en relevés.
        List<ReleveAirQualityUV> releves =
                mapper.convert(villeId, response);

        // 3. Enregistrer les relevés dans la mesure historique.
        for (ReleveAirQualityUV releve : releves) {
            repository.saveHistorical(releve);
        }

// Ne marquer l'import comme terminé qu'après les écritures.
        if (!releves.isEmpty()) {
            repository.markHistoryImportCompleted(villeId);
        }

        return releves.size();
    }
}