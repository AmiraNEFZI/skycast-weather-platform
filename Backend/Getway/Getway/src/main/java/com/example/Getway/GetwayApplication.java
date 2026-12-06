package com.example.Getway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.context.annotation.Bean;


@EnableDiscoveryClient
@SpringBootApplication
@LoadBalancerClient(name = "favorites-preferences-service", configuration = FavoritesLoadBalancerConfig.class)
public class GetwayApplication {


	public static void main(String[] args) {
		SpringApplication.run(GetwayApplication.class, args);
	}

//	@Bean
//	public RouteLocator gatewayRoutes(RouteLocatorBuilder builder) {
//		return builder.routes()
//				.route("Favorites", r -> r.path("/favorites/**")
//						.filters(f -> f.rewritePath("/favorites/(?<segment>.*)", "/api/${segment}"))
//						.uri("http://localhost:8084"))
//				.build();
//	}


}
