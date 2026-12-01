package com.skycast.gateway.config;

import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.context.annotation.Configuration;

@Configuration
@LoadBalancerClient(name = "forecast-service", configuration = ForecastLoadBalancerConfig.class)
public class LoadBalancerConfig {
}
