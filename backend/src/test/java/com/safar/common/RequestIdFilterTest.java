package com.safar.common;

import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @Test
    void generatesAndEchoesRequestIdAndClearsMdcAfterRequest() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actuator/health");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> mdcInsideChain = new AtomicReference<>();

        MockFilterChain chain = new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                mdcInsideChain.set(MDC.get(RequestIdFilter.MDC_KEY));
            }
        };

        filter.doFilter(request, response, chain);

        String echoedHeader = response.getHeader(RequestIdFilter.REQUEST_ID_HEADER);
        assertThat(echoedHeader).isNotBlank();
        assertThat(UUID.fromString(echoedHeader)).isNotNull();
        assertThat(mdcInsideChain.get()).isEqualTo(echoedHeader);
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void echoesValidIncomingRequestIdHeader() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/auth/me");
        request.addHeader(RequestIdFilter.REQUEST_ID_HEADER, "req-demo-123.abc");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> mdcInsideChain = new AtomicReference<>();

        MockFilterChain chain = new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                mdcInsideChain.set(MDC.get(RequestIdFilter.MDC_KEY));
            }
        };

        filter.doFilter(request, response, chain);

        assertThat(response.getHeader(RequestIdFilter.REQUEST_ID_HEADER)).isEqualTo("req-demo-123.abc");
        assertThat(mdcInsideChain.get()).isEqualTo("req-demo-123.abc");
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void replacesUnsafeIncomingRequestIdWithFreshUuid() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/auth/me");
        request.addHeader(RequestIdFilter.REQUEST_ID_HEADER, "bad\nlog-injection");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        String echoedHeader = response.getHeader(RequestIdFilter.REQUEST_ID_HEADER);
        assertThat(echoedHeader).isNotEqualTo("bad\nlog-injection");
        assertThat(UUID.fromString(echoedHeader)).isNotNull();
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }
}
