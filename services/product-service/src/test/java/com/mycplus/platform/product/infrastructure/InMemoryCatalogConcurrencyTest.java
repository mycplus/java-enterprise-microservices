package com.mycplus.platform.product.infrastructure;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.domain.Product;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A web server reads and saves from many threads. These tests fail when the repository methods are
 * not synchronized.
 */
class InMemoryCatalogConcurrencyTest {

    @Test
    void readsSucceedWhileAnotherThreadSaves() throws Exception {
        InMemoryCatalogRepository repository = emptyCatalog();
        try (ExecutorService threads = Executors.newFixedThreadPool(4)) {
            Future<?> writer = threads.submit(() -> {
                for (int number = 0; number < 5_000; number++) {
                    repository.saveProduct(product("SKU-" + number));
                }
            });
            List<Future<Integer>> readers = new ArrayList<>();
            for (int reader = 0; reader < 3; reader++) {
                readers.add(threads.submit(() -> {
                    int size = 0;
                    while (!writer.isDone()) {
                        size = repository.findAllProducts().size();
                    }
                    return size;
                }));
            }

            writer.get();
            for (Future<Integer> reader : readers) {
                assertThat(reader.get()).isLessThanOrEqualTo(5_000);
            }
        }
        assertThat(repository.findAllProducts()).hasSize(5_000);
    }

    @Test
    void onlyOneOfTwoSimultaneousSavesGetsTheSku() throws Exception {
        try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
            for (int round = 0; round < 5_000; round++) {
                InMemoryCatalogRepository repository = emptyCatalog();
                CyclicBarrier start = new CyclicBarrier(2);
                Callable<Boolean> save = () -> {
                    Product product = product("DESK-001");
                    start.await();
                    try {
                        repository.saveProduct(product);
                        return true;
                    } catch (IllegalStateException skuTaken) {
                        return false;
                    }
                };

                Future<Boolean> first = threads.submit(save);
                Future<Boolean> second = threads.submit(save);

                assertThat(first.get()).as("round %d", round).isNotEqualTo(second.get());
            }
        }
    }

    private static InMemoryCatalogRepository emptyCatalog() {
        return new InMemoryCatalogRepository(CatalogFixtures.categories(), List.of());
    }

    private static Product product(String sku) {
        return CatalogFixtures.active(sku, "Desk", "100.00", CatalogFixtures.DESKS);
    }
}
