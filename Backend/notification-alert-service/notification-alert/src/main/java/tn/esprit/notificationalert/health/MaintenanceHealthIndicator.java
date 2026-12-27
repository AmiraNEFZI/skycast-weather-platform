package tn.esprit.notificationalert.health;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

@Component
public class MaintenanceHealthIndicator implements HealthIndicator {

    private final boolean maintenance;

    public MaintenanceHealthIndicator(
            @Value("${app.maintenance:false}") boolean maintenance) {
        this.maintenance = maintenance;
    }

    @Override
    public Health health() {
        if (maintenance) {
            return Health.outOfService()
                    .withDetail("reason", "Instance under maintenance")
                    .build();
        }

        return Health.up()
                .withDetail("maintenance", false)
                .build();
    }
}