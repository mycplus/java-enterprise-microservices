package com.mycplus.platform.product.application;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.domain.Product;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Opt-in local comparison of a full sort and a bounded heap. The class name is outside Surefire's
 * default includes, so ordinary builds do not run it.
 *
 * <p>Run it with {@code ./mvnw -B -ntp -Dtest=TopKMeasurement test}. It reports median elapsed
 * time for one prepared list on one JVM, with warm-up and alternating order. It does not test
 * memory, garbage collection, other sizes, other comparators or production load.
 */
@Tag("benchmark")
class TopKMeasurement {

    private static final int ITEMS = 50_000;
    private static final int LIMIT = 10;
    private static final int WARMUPS = 5;
    private static final int RUNS = 15;

    @Test
    void comparesFullSortAndBoundedHeap() {
        List<Product> products = new ArrayList<>(CatalogFixtures.topKProducts(ITEMS));
        Collections.shuffle(products, new Random(42));
        Comparator<Product> ranking = ProductSort.PRICE_DESC.comparator();

        List<Product> expected = products.stream().sorted(ranking).limit(LIMIT).toList();
        assertThatTopK(products, ranking, expected);

        for (int run = 0; run < WARMUPS; run++) {
            timeSort(products, ranking);
            timeHeap(products, ranking);
        }

        long[] sortTimes = new long[RUNS];
        long[] heapTimes = new long[RUNS];
        for (int run = 0; run < RUNS; run++) {
            if (run % 2 == 0) {
                sortTimes[run] = timeSort(products, ranking);
                heapTimes[run] = timeHeap(products, ranking);
            } else {
                heapTimes[run] = timeHeap(products, ranking);
                sortTimes[run] = timeSort(products, ranking);
            }
        }
        Arrays.sort(sortTimes);
        Arrays.sort(heapTimes);

        System.out.println(String.format(
                Locale.ROOT,
                "items=%d limit=%d warmups=%d runs=%d full-sort-median-ms=%.3f "
                        + "heap-median-ms=%.3f full-sort-min-ms=%.3f full-sort-max-ms=%.3f "
                        + "heap-min-ms=%.3f heap-max-ms=%.3f jdk=%s os=%s arch=%s cpus=%d",
                ITEMS, LIMIT, WARMUPS, RUNS,
                millis(sortTimes[RUNS / 2]), millis(heapTimes[RUNS / 2]),
                millis(sortTimes[0]), millis(sortTimes[RUNS - 1]),
                millis(heapTimes[0]), millis(heapTimes[RUNS - 1]),
                Runtime.version(), System.getProperty("os.name"),
                System.getProperty("os.arch"), Runtime.getRuntime().availableProcessors()));
    }

    private static long timeSort(List<Product> products, Comparator<Product> ranking) {
        long start = System.nanoTime();
        List<Product> result = products.stream().sorted(ranking).limit(LIMIT).toList();
        long elapsed = System.nanoTime() - start;
        if (result.size() != LIMIT) {
            throw new AssertionError("full sort returned " + result.size() + " items");
        }
        return elapsed;
    }

    private static long timeHeap(List<Product> products, Comparator<Product> ranking) {
        long start = System.nanoTime();
        List<Product> result = TopK.best(products, ranking, LIMIT);
        long elapsed = System.nanoTime() - start;
        if (result.size() != LIMIT) {
            throw new AssertionError("heap returned " + result.size() + " items");
        }
        return elapsed;
    }

    private static void assertThatTopK(
            List<Product> products, Comparator<Product> ranking, List<Product> expected) {
        List<Product> actual = TopK.best(products, ranking, LIMIT);
        if (!actual.equals(expected)) {
            throw new AssertionError("heap and full sort returned different top ten");
        }
    }

    private static double millis(long nanos) {
        return nanos / 1_000_000.0;
    }

}
