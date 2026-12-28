package com.mycplus.platform.product.infrastructure;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.domain.Product;
import org.junit.jupiter.api.Test;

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
        try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
            // One save and one read per round. A reader that loops until the writer is done can keep
            // it from the lock for minutes.
            for (int round = 0; round < 5_000; round++) {
                CyclicBarrier start = new CyclicBarrier(2);
                Product product = product("SKU-" + round);

                Future<?> save = threads.submit(() -> {
                    start.await();
                    repository.saveProduct(product);
                    return null;
                });
                Future<List<Product>> read = threads.submit(() -> {
                    start.await();
                    return repository.findAllProducts();
                });

                save.get();
                assertThat(read.get().size())
                        .isBetween(round, round + 1);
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
