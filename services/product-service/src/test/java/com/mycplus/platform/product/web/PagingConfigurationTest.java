package com.mycplus.platform.product.web;

import com.mycplus.platform.product.support.CatalogTestConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "catalog.paging.default-page=1",
    "catalog.paging.default-size=2",
    "catalog.paging.max-size=3"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(CatalogTestConfiguration.class)
class PagingConfigurationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void usesConfiguredDefaultsAndMaximum() throws Exception {
        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].name").value("Ergonomic Mesh Chair"))
                .andExpect(jsonPath("$.content[1].name").value("Standing Desk Walnut"));

        mockMvc.perform(get("/api/v1/products").param("size", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(3));
        mockMvc.perform(get("/api/v1/products").param("size", "4"))
                .andExpect(status().isBadRequest());
    }
}
