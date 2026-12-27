package tn.esprit.airqualityuvservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableFeignClients
@EnableDiscoveryClient
@EnableScheduling
public class AirQualityUvServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(
                AirQualityUvServiceApplication.class,
                args
        );
    }
}