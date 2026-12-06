package com.example.Getway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClients;
import org.springframework.context.annotation.Bean;


@EnableDiscoveryClient
@SpringBootApplication
@LoadBalancerClients({
	@LoadBalancerClient(name = "favorites-preferences-service", configuration = FavoritesLoadBalancerConfig.class),
	@LoadBalancerClient(name = "forecast-service", configuration = ForecastLoadBalancerConfig.class)
})
public class GetwayApplication {


	public static void main(String[] args) {
		SpringApplication.run(GetwayApplication.class, args);
	}

}
