package tn.esprit.weatherhistory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class WeatherHistoryAnalyticsServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(WeatherHistoryAnalyticsServiceApplication.class, args);
    }
}
