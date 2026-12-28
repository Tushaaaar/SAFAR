package com.safar.common;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @Test
    void echoesValidIncomingRequestIdAndClearsMdcAfterward() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/auth/me");
        req.addHeader(RequestIdFilter.HEADER_NAME, "req-day1-001");
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicReference<String> seenMdc = new AtomicReference<>();

        FilterChain chain = (r, s) -> seenMdc.set(MDC.get(RequestIdFilter.MDC_KEY));
        filter.doFilter(req, res, chain);

        assertThat(res.getHeader(RequestIdFilter.HEADER_NAME)).isEqualTo("req-day1-001");
        assertThat(seenMdc.get()).isEqualTo("req-day1-001");
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void generatesSafeUuidWhenHeaderMissingOrUnsafe() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/actuator/health");
        req.addHeader(RequestIdFilter.HEADER_NAME, "bad\r\nheader");
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, (r, s) -> {});

        String echoed = res.getHeader(RequestIdFilter.HEADER_NAME);
        assertThat(echoed)
                .isNotBlank()
                .doesNotContain("\r", "\n", "header")
                .matches("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }
}
