package com.skycast.favoritespreferences;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;



@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients // active les clients Feign (package client)
public class FavoritesPreferencesApplication {

    public static void main(String[] args) {
        SpringApplication.run(FavoritesPreferencesApplication.class, args);
    }
}
