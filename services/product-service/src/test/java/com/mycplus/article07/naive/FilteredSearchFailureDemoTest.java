package com.mycplus.article07.naive;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.application.CatalogQueryService;
import com.mycplus.platform.product.application.CatalogRepository;
import com.mycplus.platform.product.application.Page;
import com.mycplus.platform.product.application.ProductQuery;
import com.mycplus.platform.product.application.ProductWithCategory;
import com.mycplus.platform.product.domain.Product;
import com.mycplus.platform.product.infrastructure.InMemoryCatalogRepository;
import com.mycplus.platform.product.support.ProductBuilder;
import com.mycplus.platform.product.support.ProductQueryBuilder;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Tag("failure-demo")
class FilteredSearchFailureDemoTest {

    @Test
    void aMockedRepositoryThatReturnsOnlyActiveRowsCannotSeeTheMissingFilter() {
        Product active = ProductBuilder.anActiveProduct()
                .withSku("DSK-FILTER-01")
                .withName("Visible Desk")
                .build();
        CatalogRepository repository = mock(CatalogRepository.class);
        // The mock contains no draft row, so the missing filter has nothing to leak.
        when(repository.findAllProducts()).thenReturn(List.of(active));
        ProductQuery query = ProductQueryBuilder.aProductQuery().withSearch("desk").build();
        when(repository.searchActive(eq(query), isNull()))
                .thenReturn(new Page<>(
                        List.of(new ProductWithCategory(active, "Desks")),
                        query.page(),
                        query.size(),
                        1));

        CatalogQueryService realService = new CatalogQueryService(repository);
        NaiveCatalogQueryService naiveService = new NaiveCatalogQueryService(repository);

        Page<ProductWithCategory> realPage = realService.search(query);
        Page<Product> naivePage = naiveService.search(query);

        assertThat(realPage.content()).extracting(ProductWithCategory::product).containsExactly(active);
        assertThat(naivePage.content()).containsExactlyElementsOf(
                realPage.content().stream().map(ProductWithCategory::product).toList());
        assertThat(naivePage.totalElements()).isEqualTo(realPage.totalElements());
    }

    @Test
    void theRealRepositoryRevealsTheDraftTheMockHid() {
        Product active = ProductBuilder.anActiveProduct()
                .withSku("DSK-FILTER-02")
                .withName("Visible Desk")
                .build();
        Product draft = ProductBuilder.aDraftProduct()
                .withSku("DSK-FILTER-03")
                .withName("Hidden Draft Desk")
                .build();
        InMemoryCatalogRepository repository = new InMemoryCatalogRepository(
                CatalogFixtures.categories(), List.of(active, draft));
        ProductQuery query = ProductQueryBuilder.aProductQuery().withSearch("desk").build();

        CatalogQueryService realService = new CatalogQueryService(repository);
        NaiveCatalogQueryService naiveService = new NaiveCatalogQueryService(repository);

        assertThat(realService.search(query).content()).extracting(ProductWithCategory::product)
                .containsExactly(active)
                .doesNotContain(draft);
        assertThat(realService.search(query).totalElements()).isEqualTo(1);
        assertThat(naiveService.search(query).content())
                .containsExactlyInAnyOrder(active, draft);
        assertThat(naiveService.search(query).totalElements()).isEqualTo(2);
    }
}
