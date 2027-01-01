package com.mycplus.platform.product.web;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.mycplus.article06.support.ExplodingController;
import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.support.CatalogTestConfiguration;
import com.mycplus.platform.product.support.PermissiveSecurityTestConfiguration;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({CatalogTestConfiguration.class, ExplodingController.class, PermissiveSecurityTestConfiguration.class})
class ApiErrorLoggingTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void usesTheCatalogLogLevelsAndKeepsUnexpectedDetailsOutOfTheFormattedMessage() throws Exception {
        Logger logger = (Logger) LoggerFactory.getLogger(ApiExceptionHandler.class);
        Level previous = logger.getLevel();
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        logger.setLevel(Level.DEBUG);
        try {
            mockMvc.perform(get("/api/v1/products").param("size", "101"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(post("/api/v1/admin/products")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"sku":"DSK-CORNER-01","name":"Duplicate Desk","price":"100.00","categoryId":"%s"}
                                    """.formatted(CatalogFixtures.DESKS)))
                    .andExpect(status().isConflict());
            MvcResult unexpected = mockMvc.perform(get("/api/v1/test/explode"))
                    .andExpect(status().isInternalServerError())
                    .andReturn();
            String correlationId = unexpected.getResponse().getHeader("X-Correlation-ID");

            assertThat(appender.list).anyMatch(event ->
                    event.getLevel() == Level.DEBUG
                            && event.getFormattedMessage().contains("code=INVALID_REQUEST"));
            assertThat(appender.list).anyMatch(event ->
                    event.getLevel() == Level.INFO
                            && event.getFormattedMessage().contains("code=SKU_CONFLICT"));
            ILoggingEvent error = appender.list.stream()
                    .filter(event -> event.getLevel() == Level.ERROR)
                    .findFirst()
                    .orElseThrow();
            assertThat(error.getFormattedMessage())
                    .contains("code=INTERNAL_ERROR", "status=500", "/api/v1/test/explode",
                            "correlationId=" + correlationId)
                    .doesNotContain("not-a-real-secret", "synthetic failure", "password", "db.internal");
            assertThat(error.getThrowableProxy()).isNotNull();
        }
        finally {
            logger.detachAppender(appender);
            logger.setLevel(previous);
            appender.stop();
        }
    }
}
