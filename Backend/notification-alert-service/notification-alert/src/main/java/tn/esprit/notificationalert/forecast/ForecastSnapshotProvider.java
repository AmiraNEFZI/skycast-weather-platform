package tn.esprit.notificationalert.forecast;

import tn.esprit.notificationalert.event.PrevisionsActualiseesEvent;

public interface ForecastSnapshotProvider {
    ForecastSnapshot charger(PrevisionsActualiseesEvent event);
}
