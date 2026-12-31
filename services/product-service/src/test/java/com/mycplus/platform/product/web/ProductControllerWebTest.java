package com.mycplus.platform.product.web;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.application.CatalogQueryService;
import com.mycplus.platform.product.application.Page;
import com.mycplus.platform.product.application.ProductQuery;
import com.mycplus.platform.product.application.ProductSort;
import com.mycplus.platform.product.application.ProductWithCategory;
import com.mycplus.platform.product.config.PagingProperties;
import com.mycplus.platform.product.config.WebSliceTestConfiguration;
import com.mycplus.platform.product.domain.CategoryTree;
import com.mycplus.platform.product.domain.Product;
import com.mycplus.platform.product.support.ProductBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {ProductController.class, CategoryController.class})
@ActiveProfiles("test")
@EnableConfigurationProperties(PagingProperties.class)
@Import(WebSliceTestConfiguration.class)
class ProductControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogQueryService queryService;

    @Test
    void listUsesTheConfiguredDefaultsAndMapsThePage() throws Exception {
        Product product = ProductBuilder.anActiveProduct()
                .withSku("DSK-WEB-01")
                .withName("Web Desk")
                .withPrice("429.00")
                .build();
        when(queryService.search(any(ProductQuery.class)))
                .thenReturn(new Page<>(List.of(new ProductWithCategory(product, "Chairs")), 0, 3, 1));

        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(product.id().toString()))
                .andExpect(jsonPath("$.content[0].sku").value("DSK-WEB-01"))
                .andExpect(jsonPath("$.content[0].price").value("429.00"))
                .andExpect(jsonPath("$.content[0].categoryName").value("Chairs"))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.content[0].createdAt").doesNotExist())
                .andExpect(jsonPath("$.content[0].updatedAt").doesNotExist())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(3))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));

        ArgumentCaptor<ProductQuery> query = ArgumentCaptor.forClass(ProductQuery.class);
        verify(queryService).search(query.capture());
        verifyNoMoreInteractions(queryService);
        assertThat(query.getValue()).isEqualTo(new ProductQuery("", null, ProductSort.NAME_ASC, 0, 3));
    }

    @Test
    void listMapsExplicitQueryValuesAndTrimsSearchText() throws Exception {
        when(queryService.search(any(ProductQuery.class)))
                .thenReturn(new Page<>(List.of(), 1, 2, 0));

        mockMvc.perform(get("/api/v1/products")
                        .param("search", "  Desk  ")
                        .param("categoryId", CatalogFixtures.DESKS.toString())
                        .param("sort", "PRICE_DESC")
                        .param("page", "1")
                        .param("size", "2"))
                .andExpect(status().isOk());

        ArgumentCaptor<ProductQuery> query = ArgumentCaptor.forClass(ProductQuery.class);
        verify(queryService).search(query.capture());
        assertThat(query.getValue()).isEqualTo(new ProductQuery(
                "desk", CatalogFixtures.DESKS, ProductSort.PRICE_DESC, 1, 2));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "NAME_ASC, NAME_ASC",
        "NAME_DESC, NAME_DESC",
        "PRICE_ASC, PRICE_ASC",
        "PRICE_DESC, PRICE_DESC"
    })
    void mapsTheSortAllowlistToProductSort(String parameter, ProductSort expected) throws Exception {
        when(queryService.search(any(ProductQuery.class)))
                .thenReturn(new Page<>(List.of(), 0, 3, 0));

        mockMvc.perform(get("/api/v1/products").param("sort", parameter))
                .andExpect(status().isOk());

        ArgumentCaptor<ProductQuery> query = ArgumentCaptor.forClass(ProductQuery.class);
        verify(queryService).search(query.capture());
        assertThat(query.getValue().sort()).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
        "page=-1",
        "size=6",
        "sort=createdAt",
        "categoryId=not-a-uuid",
        "page=abc",
        "size=abc"
    })
    void rejectsInvalidQueryValuesBeforeCallingTheService(String query) throws Exception {
        mockMvc.perform(get("/api/v1/products?" + query))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        verifyNoInteractions(queryService);
    }

    @Test
    void rejectsASearchLongerThanTheNameLimitAndAcceptsTheBoundary() throws Exception {
        mockMvc.perform(get("/api/v1/products").param("search", "x".repeat(121)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        verifyNoInteractions(queryService);

        when(queryService.search(any(ProductQuery.class)))
                .thenReturn(new Page<>(List.of(), 0, 3, 0));
        mockMvc.perform(get("/api/v1/products").param("search", "x".repeat(120)))
                .andExpect(status().isOk());
        verify(queryService).search(any(ProductQuery.class));
    }

    @Test
    void returnsAnActiveProductWithoutExposingInternalTimestamps() throws Exception {
        Product product = ProductBuilder.anActiveProduct()
                .withSku("DSK-WEB-02")
                .withName("Public Desk")
                .withPrice("275.00")
                .build();
        when(queryService.findActiveProduct(product.id()))
                .thenReturn(Optional.of(new ProductWithCategory(product, "Chairs")));

        mockMvc.perform(get("/api/v1/products/{id}", product.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("DSK-WEB-02"))
                .andExpect(jsonPath("$.name").value("Public Desk"))
                .andExpect(jsonPath("$.price").value("275.00"))
                .andExpect(jsonPath("$.categoryName").value("Chairs"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.createdAt").doesNotExist())
                .andExpect(jsonPath("$.updatedAt").doesNotExist());
        verify(queryService).findActiveProduct(product.id());
        verifyNoMoreInteractions(queryService);
    }

    @Test
    void returnsNotFoundWhenNoActiveProductIsFound() throws Exception {
        UUID missing = UUID.randomUUID();
        when(queryService.findActiveProduct(missing)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/products/{id}", missing))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"))
                .andExpect(jsonPath("$.instance").value("/api/v1/products/" + missing));
        verify(queryService).findActiveProduct(missing);
        verifyNoMoreInteractions(queryService);
    }

    @Test
    void rejectsAnInvalidProductId() throws Exception {
        mockMvc.perform(get("/api/v1/products/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        verifyNoInteractions(queryService);
    }

    @Test
    void returnsTheCategoryTreeInTreeOrder() throws Exception {
        when(queryService.categoryTree()).thenReturn(new CategoryTree(CatalogFixtures.categories()));

        MvcResult result = mockMvc.perform(get("/api/v1/categories"))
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
                .andExpect(jsonPath("$[1].children[0].children.length()").value(0))
                .andReturn();

        assertThat(result.getResponse().getHeader("X-Correlation-ID")).isNotBlank();
        verify(queryService).categoryTree();
        verifyNoMoreInteractions(queryService);
    }
}
