package com.mycplus.platform.product.application;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.domain.Product;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Compares a full sort for a top-ten list with a bounded heap. Both produce the same items; the
 * comparison counts show how much more of the catalog the full sort touches.
 */
@Tag("failure-demo")
class TopKFailureDemoTest {

    @Test
    void fullSortAndBoundedHeapReturnTheSameTopTen() {
        List<Product> products = new ArrayList<>(CatalogFixtures.topKProducts(10_000));
        Collections.shuffle(products, new Random(42));
        Comparator<Product> ranking = ProductSort.PRICE_DESC.comparator();

        AtomicLong sortCalls = new AtomicLong();
        Comparator<Product> sorting = (left, right) -> {
            sortCalls.incrementAndGet();
            return ranking.compare(left, right);
        };
        List<Product> allSorted = products.stream().sorted(sorting).toList();
        List<Product> topTenBySort = List.copyOf(allSorted.subList(0, 10));

        AtomicLong heapCalls = new AtomicLong();
        Comparator<Product> heapRanking = (left, right) -> {
            heapCalls.incrementAndGet();
            return ranking.compare(left, right);
        };
        List<Product> topTenByHeap = TopK.best(products, heapRanking, 10);

        assertThat(allSorted).hasSize(10_000);
        assertThat(topTenBySort).hasSize(10);
        assertThat(topTenByHeap).containsExactlyElementsOf(topTenBySort);
        System.out.println(
                "items=10000 limit=10 full-sort-comparator-calls=" + sortCalls.get()
                        + " heap-path-comparator-calls=" + heapCalls.get());
    }
}
