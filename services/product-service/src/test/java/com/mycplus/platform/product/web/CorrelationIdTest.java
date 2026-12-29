package com.mycplus.platform.product.web;

import com.jayway.jsonpath.JsonPath;
import com.mycplus.platform.product.support.CatalogTestConfiguration;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(CatalogTestConfiguration.class)
class CorrelationIdTest {

    private static final String HEADER = "X-Correlation-ID";
    private static final String UUID_PATTERN =
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void echoesASafeCallerSuppliedIdOnASuccessResponse() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/products")
                        .param("size", "1")
                        .header(HEADER, "trace-abc_1:2"))
                .andExpect(status().isOk())
                .andExpect(header().string(HEADER, "trace-abc_1:2"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain("correlationId");
    }

    @Test
    void generatesAnIdWhenTheHeaderIsMissing() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/products").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(header().exists(HEADER))
                .andReturn();
        assertThat(result.getResponse().getHeader(HEADER)).matches(UUID_PATTERN);
    }

    @Test
    void echoesASafeIdInTheErrorBody() throws Exception {
        UUID missing = UUID.randomUUID();
        MvcResult result = mockMvc.perform(get("/api/v1/products/{id}", missing)
                        .header(HEADER, "req-2026-12-29.01"))
                .andExpect(status().isNotFound())
                .andExpect(header().string(HEADER, "req-2026-12-29.01"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.correlationId").value("req-2026-12-29.01"))
                .andReturn();
        assertThat(result.getResponse().getHeader(HEADER)).isEqualTo("req-2026-12-29.01");
    }

    @Test
    void replacesUnsafeIdsWithAGeneratedUuidInHeaderAndBody() throws Exception {
        for (String unsafe : new String[] {"bad value!", "x".repeat(65)}) {
            MvcResult result = mockMvc.perform(get("/api/v1/products/{id}", UUID.randomUUID())
                            .header(HEADER, unsafe))
                    .andExpect(status().isNotFound())
                    .andExpect(header().exists(HEADER))
                    .andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"))
                    .andReturn();
            String generated = result.getResponse().getHeader(HEADER);
            assertThat(generated).matches(UUID_PATTERN).isNotEqualTo(unsafe);
            assertThat((String) JsonPath.read(
                    result.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.correlationId"))
                    .isEqualTo(generated);
        }
    }

    @Test
    void putsTheIdInMdcForTheRequestAndRestoresThePreviousValue() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/products");
        request.addHeader(HEADER, "mdc-trace-1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> observed = new AtomicReference<>();
        MDC.put(CorrelationIdFilter.MDC_KEY, "outer");
        try {
            new CorrelationIdFilter().doFilter(
                    request, response, (servletRequest, servletResponse) ->
                            observed.set(MDC.get(CorrelationIdFilter.MDC_KEY)));
            assertThat(observed.get()).isEqualTo("mdc-trace-1");
            assertThat(response.getHeader(HEADER)).isEqualTo("mdc-trace-1");
            assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isEqualTo("outer");
        }
        finally {
            MDC.remove(CorrelationIdFilter.MDC_KEY);
        }
    }
}
