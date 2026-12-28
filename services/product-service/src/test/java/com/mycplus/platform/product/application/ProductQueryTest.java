package com.mycplus.platform.product.application;

import com.mycplus.platform.product.CatalogFixtures;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductQueryTest {

    @Test
    void normalizesSearchText() {
        ProductQuery query = new ProductQuery(
                "  DESK  ", CatalogFixtures.DESKS, ProductSort.NAME_ASC, 0, 20);

        assertThat(query.search()).isEqualTo("desk");
        assertThat(query.categoryId()).isEqualTo(CatalogFixtures.DESKS);
        assertThat(new ProductQuery(null, null, ProductSort.NAME_ASC, 0, 20).search()).isEmpty();
        assertThat(new ProductQuery("   ", null, ProductSort.NAME_ASC, 0, 20).search()).isEmpty();
    }

    @Test
    void acceptsTheSmallestPageAndNoCategory() {
        ProductQuery query = new ProductQuery("", null, ProductSort.PRICE_DESC, 0, 1);

        assertThat(query.page()).isZero();
        assertThat(query.size()).isEqualTo(1);
        assertThat(query.categoryId()).isNull();
        assertThat(query.sort()).isEqualTo(ProductSort.PRICE_DESC);
    }

    @Test
    void rejectsAnUnsetSortAndInvalidBounds() {
        assertThatThrownBy(() -> new ProductQuery("", null, null, 0, 20))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sort");
        assertThatThrownBy(() -> new ProductQuery("", null, ProductSort.NAME_ASC, -1, 20))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("page");
        assertThatThrownBy(() -> new ProductQuery("", null, ProductSort.NAME_ASC, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("size");
    }
}
