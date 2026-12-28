package com.mycplus.article05.naive;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.domain.PublicationStatus;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Shows the hole a whole-entity request body leaves open. The naive controller is test-only and
 * lives outside the application's scanned package.
 */
@Tag("failure-demo")
class RequestBodyFailureDemoTest {

    private static final UUID CLIENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Test
    void bindingAWholeProductBodyLetsTheClientChooseIdAndStatus() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new NaiveProductController()).build();

        mockMvc.perform(post("/api/v1/naive/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":"%s","sku":"DSK-NAIVE-01","name":"Naive Desk","price":"199.00","categoryId":"%s","status":"ACTIVE"}
                                """.formatted(CLIENT_ID, CatalogFixtures.DESKS)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(CLIENT_ID.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @RequestMapping("/api/v1/naive/products")
    @RestController
    static class NaiveProductController {

        @PostMapping
        @ResponseBody
        @ResponseStatus(HttpStatus.CREATED)
        public NaiveProduct create(@RequestBody NaiveProduct product) {
            return product;
        }
    }

    public record NaiveProduct(
            UUID id,
            String sku,
            String name,
            String price,
            UUID categoryId,
            PublicationStatus status) {
    }
}
