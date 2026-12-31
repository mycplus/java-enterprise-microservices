package com.mycplus.platform.product.application;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.domain.Product;
import com.mycplus.platform.product.domain.PublicationStatus;
import com.mycplus.platform.product.infrastructure.InMemoryCatalogRepository;
import com.mycplus.platform.product.support.MutableClock;
import com.mycplus.platform.product.support.ProductDetailsBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CatalogAdminServiceStateTest {

    private final MutableClock clock = new MutableClock(MutableClock.T0);
    private InMemoryCatalogRepository repository;
    private CatalogAdminService service;
    private CatalogQueryService queries;

    @BeforeEach
    void setUp() {
        clock.set(MutableClock.T0);
        repository = new InMemoryCatalogRepository(CatalogFixtures.categories(), List.of());
        service = new CatalogAdminService(repository, clock);
        queries = new CatalogQueryService(repository);
    }

    @Test
    void createStoresADraftAndPublishMakesItVisible() {
        Product created = service.create(ProductDetailsBuilder.aProductDetails()
                .withSku("DSK-STATE-01")
                .withName("State Desk")
                .withPrice("349.00")
                .build()).product();

        assertThat(created.status()).isEqualTo(PublicationStatus.DRAFT);
        assertThat(created.createdAt()).isEqualTo(MutableClock.T0);
        assertThat(created.updatedAt()).isEqualTo(MutableClock.T0);
        assertThat(repository.findProductById(created.id())).contains(created);
        assertThat(queries.findActiveProduct(created.id())).isEmpty();

        clock.set(MutableClock.T1);
        Product published = service.publish(created.id()).product();

        assertThat(published.status()).isEqualTo(PublicationStatus.ACTIVE);
        assertThat(published.createdAt()).isEqualTo(MutableClock.T0);
        assertThat(published.updatedAt()).isEqualTo(MutableClock.T1);
        assertThat(repository.findProductById(created.id())).contains(published);
        assertThat(queries.findActiveProduct(created.id())).map(ProductWithCategory::product)
                .contains(published);
    }

    @Test
    void updatePreservesStatusAndCreationTimeWhileAdvancingUpdateTime() {
        Product created = service.create(ProductDetailsBuilder.aProductDetails()
                .withSku("DSK-STATE-02")
                .withName("Original Desk")
                .build()).product();
        clock.set(MutableClock.T1);
        Product published = service.publish(created.id()).product();
        clock.set(MutableClock.T2);

        Product changed = service.update(published.id(), ProductDetailsBuilder.aProductDetails()
                .withSku("DSK-STATE-03")
                .withName("Renamed Desk")
                .withPrice("425.50")
                .withCategoryId(CatalogFixtures.STANDING_DESKS)
                .build()).product();

        assertThat(changed.id()).isEqualTo(published.id());
        assertThat(changed.status()).isEqualTo(PublicationStatus.ACTIVE);
        assertThat(changed.sku().value()).isEqualTo("DSK-STATE-03");
        assertThat(changed.name()).isEqualTo("Renamed Desk");
        assertThat(changed.price().amount().toPlainString()).isEqualTo("425.50");
        assertThat(changed.categoryId()).isEqualTo(CatalogFixtures.STANDING_DESKS);
        assertThat(changed.createdAt()).isEqualTo(MutableClock.T0);
        assertThat(changed.updatedAt()).isEqualTo(MutableClock.T2);
        assertThat(repository.findAllProducts()).containsExactly(changed);
    }

    @Test
    void archiveIsFinalAndIllegalOrRepeatedActionsAreRejected() {
        Product created = service.create(ProductDetailsBuilder.aProductDetails()
                .withSku("DSK-STATE-04")
                .withName("Lifecycle Desk")
                .build()).product();
        clock.set(MutableClock.T1);

        assertThatThrownBy(() -> service.unpublish(created.id()))
                .isInstanceOf(ProductStateException.class);
        Product published = service.publish(created.id()).product();
        assertThat(published.status()).isEqualTo(PublicationStatus.ACTIVE);

        Product archived = service.archive(published.id()).product();
        assertThat(archived.status()).isEqualTo(PublicationStatus.ARCHIVED);
        assertThat(archived.createdAt()).isEqualTo(MutableClock.T0);
        assertThat(archived.updatedAt()).isEqualTo(MutableClock.T1);

        clock.set(MutableClock.T2);
        assertThatThrownBy(() -> service.update(archived.id(), ProductDetailsBuilder.aProductDetails()
                .withSku("DSK-STATE-05")
                .build()))
                .isInstanceOf(ProductStateException.class);
        assertThatThrownBy(() -> service.publish(archived.id()))
                .isInstanceOf(ProductStateException.class);
        assertThatThrownBy(() -> service.unpublish(archived.id()))
                .isInstanceOf(ProductStateException.class);
        assertThatThrownBy(() -> service.archive(archived.id()))
                .isInstanceOf(ProductStateException.class);
        assertThat(service.get(archived.id()).product()).isEqualTo(archived);
        assertThat(repository.findAllProducts()).containsExactly(archived);
    }

    @Test
    void duplicateSkuIsRejectedAndLeavesTheFirstProduct() {
        Product first = service.create(ProductDetailsBuilder.aProductDetails()
                .withSku("DSK-STATE-06")
                .withName("First Desk")
                .build()).product();
        clock.set(MutableClock.T1);

        assertThatThrownBy(() -> service.create(ProductDetailsBuilder.aProductDetails()
                .withSku("DSK-STATE-06")
                .withName("Second Desk")
                .withPrice("120.00")
                .build()))
                .isInstanceOf(SkuConflictException.class);

        assertThat(repository.findAllProducts()).containsExactly(first);
        assertThat(repository.findProductById(first.id())).contains(first);
    }

    @Test
    void renamingAProductReleasesItsOldSkuForReuse() {
        Product first = service.create(ProductDetailsBuilder.aProductDetails()
                .withSku("DSK-STATE-07")
                .withName("First Desk")
                .build()).product();
        Product second = service.create(ProductDetailsBuilder.aProductDetails()
                .withSku("DSK-STATE-08")
                .withName("Second Desk")
                .build()).product();
        clock.set(MutableClock.T1);

        Product renamed = service.update(second.id(), ProductDetailsBuilder.aProductDetails()
                .withSku("DSK-STATE-09")
                .withName("Second Desk Renamed")
                .build()).product();
        Product reused = service.create(ProductDetailsBuilder.aProductDetails()
                .withSku("DSK-STATE-08")
                .withName("Reused Sku Desk")
                .build()).product();

        assertThat(renamed.sku().value()).isEqualTo("DSK-STATE-09");
        assertThat(reused.sku().value()).isEqualTo("DSK-STATE-08");
        assertThat(repository.findAllProducts()).containsExactlyInAnyOrder(first, renamed, reused);
    }

    @Test
    void unknownCategoryAndMissingProductFailWithoutChangingState() {
        UUID unknownCategory = UUID.randomUUID();
        assertThatThrownBy(() -> service.create(ProductDetailsBuilder.aProductDetails()
                .withSku("DSK-STATE-10")
                .withCategoryId(unknownCategory)
                .build()))
                .isInstanceOf(CategoryNotFoundException.class);
        assertThat(repository.findAllProducts()).isEmpty();

        UUID missing = UUID.randomUUID();
        assertThatThrownBy(() -> service.get(missing)).isInstanceOf(ProductNotFoundException.class);
        assertThatThrownBy(() -> service.update(missing, ProductDetailsBuilder.aProductDetails().build()))
                .isInstanceOf(ProductNotFoundException.class);
        assertThatThrownBy(() -> service.publish(missing)).isInstanceOf(ProductNotFoundException.class);
        assertThat(repository.findAllProducts()).isEmpty();
    }

    @Test
    void activeProductCannotBePublishedAgainAndDraftCannotBeUnpublished() {
        Product draft = service.create(ProductDetailsBuilder.aProductDetails()
                .withSku("DSK-STATE-11")
                .withName("Active Desk")
                .build()).product();
        assertThatThrownBy(() -> service.unpublish(draft.id()))
                .isInstanceOf(ProductStateException.class);

        Product active = service.publish(draft.id()).product();
        assertThatThrownBy(() -> service.publish(active.id()))
                .isInstanceOf(ProductStateException.class);
        assertThat(repository.findAllProducts()).containsExactly(active);
    }
}
