package com.mycplus.platform.product.web;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.support.CatalogTestConfiguration;
import com.mycplus.platform.product.support.TestCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(CatalogTestConfiguration.class)
class ProductApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestCatalog catalog;

    @Test
    void returnsTheConfiguredFirstPageOfActiveProducts() throws Exception {
        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(3))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[0].name").value("Corner Desk Oak"))
                .andExpect(jsonPath("$.content[0].price").value("429.00"))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.content[1].name").value("Electric Standing Desk Pro"))
                .andExpect(jsonPath("$.content[2].name").value("Ergonomic Mesh Chair"));
    }

    @Test
    void walksPagesInPriceOrderAndReturnsAnEmptyPagePastTheEnd() throws Exception {
        mockMvc.perform(get("/api/v1/products")
                        .param("page", "1")
                        .param("size", "2")
                        .param("sort", "PRICE_ASC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].name").value("Corner Desk Oak"))
                .andExpect(jsonPath("$.content[1].name").value("Standing Desk Walnut"));

        mockMvc.perform(get("/api/v1/products")
                        .param("page", "3")
                        .param("size", "2")
                        .param("sort", "PRICE_ASC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(3))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void filtersByCategorySubtreeAndSearchWithAnAllowedSort() throws Exception {
        mockMvc.perform(get("/api/v1/products")
                        .param("categoryId", CatalogFixtures.DESKS.toString())
                        .param("search", "desk")
                        .param("sort", "PRICE_DESC")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[0].name").value("Electric Standing Desk Pro"))
                .andExpect(jsonPath("$.content[1].name").value("Standing Desk Walnut"))
                .andExpect(jsonPath("$.content[2].name").value("Corner Desk Oak"));

        mockMvc.perform(get("/api/v1/products")
                        .param("categoryId", CatalogFixtures.CHAIRS.toString())
                        .param("search", "chair")
                        .param("sort", "NAME_DESC")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].name").value("Task Chair"))
                .andExpect(jsonPath("$.content[1].name").value("Ergonomic Mesh Chair"));
    }

    @Test
    void searchesSkusAsWellAsNames() throws Exception {
        mockMvc.perform(get("/api/v1/products").param("search", "CHR-MESH-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Ergonomic Mesh Chair"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
        "size=6",
        "size=0",
        "page=-1",
        "sort=createdAt",
        "sort=price_asc",
        "sort=",
        "categoryId=not-a-uuid",
        "page=abc",
        "size=abc"
    })
    void rejectsInvalidListingParameters(String query) throws Exception {
        mockMvc.perform(get("/api/v1/products?" + query))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsASearchLongerThanTheNameLimit() throws Exception {
        mockMvc.perform(get("/api/v1/products").param("search", "a".repeat(121)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/products").param("search", "a".repeat(120)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void returnsAnEmptyPageForAnUnknownCategoryFilter() throws Exception {
        mockMvc.perform(get("/api/v1/products").param("categoryId", UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @Test
    void returnsAnActiveProductAndHidesDraftArchivedAndMissingProducts() throws Exception {
        mockMvc.perform(get("/api/v1/products/{id}", catalog.cornerDesk().id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("DSK-CORNER-01"))
                .andExpect(jsonPath("$.price").value("429.00"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/v1/products/{id}", catalog.draftDesk().id()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/products/{id}", catalog.archivedChair().id()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/products/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsAnInvalidProductId() throws Exception {
        mockMvc.perform(get("/api/v1/products/not-a-uuid"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsTheCategoryTreeInTreeOrder() throws Exception {
        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Desks"))
                .andExpect(jsonPath("$[0].children.length()").value(2))
                .andExpect(jsonPath("$[0].children[0].name").value("Corner Desks"))
                .andExpect(jsonPath("$[0].children[0].children.length()").value(0))
                .andExpect(jsonPath("$[0].children[1].name").value("Standing Desks"))
                .andExpect(jsonPath("$[0].children[1].children[0].name").value("Electric Standing Desks"))
                .andExpect(jsonPath("$[1].name").value("Seating"))
                .andExpect(jsonPath("$[1].children[0].name").value("Chairs"))
                .andExpect(jsonPath("$[1].children[0].children.length()").value(0));
    }
}
