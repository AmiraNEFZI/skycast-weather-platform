package com.ms1.ms1.config;

import feign.RequestInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * OpenFeign configuration for calls to MS2 ({@code irrigation-service}).
 *
 * <p>MS2's active restrictions endpoint requires an authenticated USER/ADMIN token. MS1 therefore
 * forwards the incoming caller's {@code Authorization} header instead of using a separate service
 * account, so MS2 applies the same Keycloak permissions as the original request. Outside a web
 * request (for example internal/scheduled calls) no header is added.</p>
 */
@Configuration(proxyBeanMethods = false)
public class IrrigationFeignConfig {

    @Bean
    public RequestInterceptor authorizationHeaderForwarder() {
        return template -> {
            boolean alreadyPresent = template.headers().keySet().stream()
                    .anyMatch(HttpHeaders.AUTHORIZATION::equalsIgnoreCase);
            if (alreadyPresent) {
                return;
            }
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
                HttpServletRequest request = attributes.getRequest();
                String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
                if (authorization != null && !authorization.isBlank()) {
                    template.header(HttpHeaders.AUTHORIZATION, authorization);
                }
            }
        };
    }
}
