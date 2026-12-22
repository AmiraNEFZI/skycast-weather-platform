package com.ms1.ms1.config;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Collection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IrrigationFeignConfigTest {

    private final RequestInterceptor interceptor = new IrrigationFeignConfig().authorizationHeaderForwarder();

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static RequestTemplate template() {
        return new RequestTemplate()
                .method("GET")
                .target("http://irrigation-service/api/irrigation/restrictions/actives");
    }

    private static Collection<String> values(RequestTemplate template, String headerName) {
        return template.headers().entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(headerName))
                .flatMap(entry -> entry.getValue().stream())
                .toList();
    }

    @Test
    void forwardsCallerAuthorizationHeaderToMs2() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer caller-token");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        RequestTemplate template = template();
        interceptor.apply(template);

        assertThat(values(template, HttpHeaders.AUTHORIZATION)).containsExactly("Bearer caller-token");
    }

    @Test
    void addsNoHeaderWhenCallerHasNoToken() {
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(new MockHttpServletRequest()));

        RequestTemplate template = template();
        interceptor.apply(template);

        assertThat(values(template, HttpHeaders.AUTHORIZATION)).isEmpty();
    }

    @Test
    void addsNoHeaderOutsideWebRequest() {
        RequestTemplate template = template();
        interceptor.apply(template);

        assertThat(values(template, HttpHeaders.AUTHORIZATION)).isEmpty();
    }

    @Test
    void doesNotDuplicateAnExplicitAuthorizationHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer caller-token");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        RequestTemplate template = template().header(HttpHeaders.AUTHORIZATION, "Bearer explicit-token");
        interceptor.apply(template);

        assertThat(values(template, HttpHeaders.AUTHORIZATION))
                .containsExactlyInAnyOrderElementsOf(List.of("Bearer explicit-token"));
    }
}
