package com.mycplus.platform.product.application;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.domain.Product;
import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

class ProductSortTest {

    private final Product deskLower = CatalogFixtures.active(
            "SORT-A", "desk", "10.00", CatalogFixtures.DESKS);
    private final Product deskUpper = CatalogFixtures.active(
            "SORT-B", "Desk", "20.00", CatalogFixtures.DESKS);
    private final Product lampExpensive = CatalogFixtures.active(
            "SORT-C", "Lamp", "20.00", CatalogFixtures.DESKS);
    private final Product lampCheap = CatalogFixtures.active(
            "SORT-D", "Lamp", "5.00", CatalogFixtures.DESKS);

    private static List<Product> byId(Product... products) {
        return java.util.Arrays.stream(products)
                .sorted(Comparator.comparing(Product::id))
                .toList();
    }

    @Test
    void nameOrdersIgnoreCaseAndBreakTiesById() {
        List<Product> desksById = byId(deskLower, deskUpper);
        List<Product> lampsById = byId(lampExpensive, lampCheap);
        List<Product> all = List.of(deskLower, deskUpper, lampExpensive, lampCheap);

        assertThat(all.stream().sorted(ProductSort.NAME_ASC.comparator()).toList())
                .containsExactlyElementsOf(concat(desksById, lampsById));
        assertThat(all.stream().sorted(ProductSort.NAME_DESC.comparator()).toList())
                .containsExactlyElementsOf(concat(lampsById, desksById));
    }

    @Test
    void priceOrdersUseTheNumericAmountAndBreakTiesById() {
        List<Product> expensiveById = byId(deskUpper, lampExpensive);
        List<Product> all = List.of(deskLower, deskUpper, lampExpensive, lampCheap);

        assertThat(all.stream().sorted(ProductSort.PRICE_ASC.comparator()).toList())
                .containsExactly(lampCheap, deskLower, expensiveById.get(0), expensiveById.get(1));
        assertThat(all.stream().sorted(ProductSort.PRICE_DESC.comparator()).toList())
                .containsExactly(expensiveById.get(0), expensiveById.get(1), deskLower, lampCheap);
    }

    @Test
    void priceComparisonHandlesTheLargestCatalogAmount() {
        Product huge = CatalogFixtures.active(
                "SORT-HUGE", "Huge", "99999999999999999.99", CatalogFixtures.DESKS);
        Product small = CatalogFixtures.active(
                "SORT-SMALL", "Small", "0.01", CatalogFixtures.DESKS);

        assertThat(ProductSort.PRICE_ASC.comparator().compare(small, huge)).isNegative();
        assertThat(ProductSort.PRICE_DESC.comparator().compare(huge, small)).isNegative();
    }

    @Test
    void aTreeSetOrderedByPriceDropsAProductWithTheSamePrice() {
        Comparator<Product> byPrice = Comparator.comparing(product -> product.price().amount());

        Set<Product> products = new TreeSet<>(byPrice);
        products.add(deskUpper);
        products.add(lampExpensive);

        assertThat(deskUpper).isNotEqualTo(lampExpensive);
        assertThat(products).hasSize(1);
    }

    @Test
    void everyOrderIsReflexiveAntisymmetricAndTransitive() {
        List<Product> products = List.of(deskLower, deskUpper, lampExpensive, lampCheap);
        for (ProductSort sort : ProductSort.values()) {
            Comparator<Product> comparator = sort.comparator();
            for (Product left : products) {
                assertThat(comparator.compare(left, left)).isZero();
                for (Product right : products) {
                    assertThat(Integer.signum(comparator.compare(left, right)))
                            .isEqualTo(-Integer.signum(comparator.compare(right, left)));
                    for (Product third : products) {
                        if (comparator.compare(left, right) <= 0
                                && comparator.compare(right, third) <= 0) {
                            assertThat(comparator.compare(left, third)).isLessThanOrEqualTo(0);
                        }
                    }
                }
            }
        }
    }

    private static List<Product> concat(List<Product> first, List<Product> second) {
        return java.util.stream.Stream.concat(first.stream(), second.stream()).toList();
    }
}
