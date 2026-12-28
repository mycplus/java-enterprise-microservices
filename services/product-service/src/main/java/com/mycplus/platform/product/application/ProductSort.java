package com.mycplus.platform.product.application;

import com.mycplus.platform.product.domain.Product;

import java.util.Comparator;

/**
 * The sort orders offered to catalog readers.
 *
 * <p>Names are compared without case. Prices are compared with {@code BigDecimal.compareTo}, not
 * subtraction. Every order breaks ties by product id, ascending, so pages stay stable. These
 * comparators sort by fields rather than identity and are therefore not consistent with
 * {@link Product#equals(Object)}; use them with lists, not sorted sets.
 */
public enum ProductSort {

    NAME_ASC(Comparator
            .comparing((Product product) -> product.name(), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(Product::id)),
    NAME_DESC(Comparator
            .comparing((Product product) -> product.name(), String.CASE_INSENSITIVE_ORDER)
            .reversed()
            .thenComparing(Product::id)),
    PRICE_ASC(Comparator
            .comparing((Product product) -> product.price().amount())
            .thenComparing(Product::id)),
    PRICE_DESC(Comparator
            .comparing((Product product) -> product.price().amount())
            .reversed()
            .thenComparing(Product::id));

    private final Comparator<Product> comparator;

    ProductSort(Comparator<Product> comparator) {
        this.comparator = comparator;
    }

    public Comparator<Product> comparator() {
        return comparator;
    }
}
