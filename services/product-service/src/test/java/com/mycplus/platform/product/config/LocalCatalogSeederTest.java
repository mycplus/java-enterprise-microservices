package com.mycplus.platform.product.config;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.application.CatalogRepository;
import com.mycplus.platform.product.domain.Money;
import com.mycplus.platform.product.domain.Product;
import com.mycplus.platform.product.domain.PublicationStatus;
import com.mycplus.platform.product.domain.Sku;
import com.mycplus.platform.product.support.MutableClock;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LocalCatalogSeederTest {

    private final CatalogRepository repository = mock(CatalogRepository.class);
    private final MutableClock clock = new MutableClock(MutableClock.T0);
    private final LocalCatalogSeeder seeder = new LocalCatalogSeeder(repository, clock);

    @Test
    void seedsTwelveSampleProductsWhenTheTableIsEmpty() {
        when(repository.findAllProducts()).thenReturn(List.of());

        seeder.run(null);

        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(repository, times(12)).saveProduct(saved.capture());
        assertThat(saved.getAllValues()).extracting(product -> product.sku().value())
                .containsExactly(
                        "CHR-MESH-01", "CHR-TASK-01", "CHR-STOOL-01",
                        "DSK-CORNER-01", "DSK-CORNER-02", "DSK-STAND-01",
                        "DSK-ELEC-01", "DSK-ELEC-02", "DSK-WRITE-01",
                        "DSK-CORNER-03", "CHR-LOUNGE-01", "CHR-EXEC-01");
        assertThat(saved.getAllValues()).extracting(Product::status)
                .containsOnly(PublicationStatus.ACTIVE, PublicationStatus.DRAFT, PublicationStatus.ARCHIVED);
        assertThat(saved.getAllValues()).allSatisfy(product ->
                assertThat(product.createdAt()).isEqualTo(MutableClock.T0));
    }

    @Test
    void leavesExistingProductsAlone() {
        when(repository.findAllProducts()).thenReturn(List.of(
                Product.create(
                        new Sku("KEEP-001"),
                        "Kept Desk",
                        Money.usd("10.00"),
                        CatalogFixtures.DESKS,
                        MutableClock.T0)));

        seeder.run(null);

        verify(repository, never()).saveProduct(any());
    }
}
