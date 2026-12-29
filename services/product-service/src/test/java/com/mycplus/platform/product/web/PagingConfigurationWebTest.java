package com.mycplus.platform.product.web;

import com.mycplus.platform.product.application.CatalogQueryService;
import com.mycplus.platform.product.application.Page;
import com.mycplus.platform.product.application.ProductQuery;
import com.mycplus.platform.product.config.PagingProperties;
import com.mycplus.platform.product.config.WebSliceTestConfiguration;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = ProductController.class,
        properties = {
            "catalog.paging.default-page=1",
            "catalog.paging.default-size=2",
            "catalog.paging.max-size=3"
        })
@ActiveProfiles("test")
@EnableConfigurationProperties(PagingProperties.class)
@Import(WebSliceTestConfiguration.class)
class PagingConfigurationWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogQueryService queryService;

    @Test
    void usesConfiguredDefaultsAndMaximum() throws Exception {
        when(queryService.search(any(ProductQuery.class))).thenAnswer(invocation -> {
            ProductQuery query = invocation.getArgument(0);
            return new Page<>(List.of(), query.page(), query.size(), 5);
        });

        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content.length()").value(0));

        mockMvc.perform(get("/api/v1/products").param("size", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        mockMvc.perform(get("/api/v1/products").param("size", "4"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.detail").value("size must be between 1 and 3"));

        ArgumentCaptor<ProductQuery> query = ArgumentCaptor.forClass(ProductQuery.class);
        verify(queryService, times(2)).search(query.capture());
        verifyNoMoreInteractions(queryService);
        assertThat(query.getAllValues()).extracting(ProductQuery::page).containsOnly(1);
        assertThat(query.getAllValues()).extracting(ProductQuery::size).containsExactly(2, 3);
    }
}
