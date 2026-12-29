package com.mycplus.platform.product.application;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.domain.Category;
import com.mycplus.platform.product.domain.Product;
import com.mycplus.platform.product.domain.PublicationStatus;
import com.mycplus.platform.product.support.MutableClock;
import com.mycplus.platform.product.support.ProductBuilder;
import com.mycplus.platform.product.support.ProductDetailsBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogAdminServiceTest {

    private static final Category DESKS =
            new Category(CatalogFixtures.DESKS, "Desks", null);
    private static final Category STANDING_DESKS =
            new Category(CatalogFixtures.STANDING_DESKS, "Standing Desks", CatalogFixtures.DESKS);

    @Mock
    private CatalogRepository repository;

    @Captor
    private ArgumentCaptor<Product> savedProduct;

    private final MutableClock clock = new MutableClock(MutableClock.T0);
    private CatalogAdminService service;

    @BeforeEach
    void setUp() {
        clock.set(MutableClock.T0);
        service = new CatalogAdminService(repository, clock);
    }

    @Test
    void createSavesARealDraftAtTheCurrentClockInstant() {
        when(repository.findCategoryById(CatalogFixtures.DESKS)).thenReturn(Optional.of(DESKS));
        ProductDetails details = ProductDetailsBuilder.aProductDetails()
                .withSku("DSK-SERVICE-01")
                .withName("  Service Desk  ")
                .withPrice("429.00")
                .build();

        Product created = service.create(details);

        assertThat(created.status()).isEqualTo(PublicationStatus.DRAFT);
        assertThat(created.sku().value()).isEqualTo("DSK-SERVICE-01");
        assertThat(created.name()).isEqualTo("Service Desk");
        assertThat(created.price().amount().toPlainString()).isEqualTo("429.00");
        assertThat(created.createdAt()).isEqualTo(MutableClock.T0);
        assertThat(created.updatedAt()).isEqualTo(MutableClock.T0);
        verify(repository).findCategoryById(CatalogFixtures.DESKS);
        verify(repository).saveProduct(savedProduct.capture());
        verifyNoMoreInteractions(repository);
        assertThat(savedProduct.getValue()).isSameAs(created);
    }

    @Test
    void unknownCategoryStopsBeforeSaving() {
        UUID unknown = UUID.randomUUID();
        when(repository.findCategoryById(unknown)).thenReturn(Optional.empty());
        ProductDetails details = ProductDetailsBuilder.aProductDetails()
                .withCategoryId(unknown)
                .build();

        assertThatThrownBy(() -> service.create(details))
                .isInstanceOf(CategoryNotFoundException.class)
                .hasMessageContaining(unknown.toString());

        verify(repository).findCategoryById(unknown);
        verify(repository, never()).saveProduct(any());
        verifyNoMoreInteractions(repository);
    }

    @Test
    void createRejectsDomainInvalidDetailsWithoutSaving() {
        when(repository.findCategoryById(CatalogFixtures.DESKS)).thenReturn(Optional.of(DESKS));
        ProductDetails details = ProductDetailsBuilder.aProductDetails()
                .withName("Desk\u0007")
                .build();

        assertThatThrownBy(() -> service.create(details))
                .isInstanceOf(InvalidProductException.class)
                .hasMessageContaining("control characters");

        verify(repository).findCategoryById(CatalogFixtures.DESKS);
        verify(repository, never()).saveProduct(any());
        verifyNoMoreInteractions(repository);
    }

    @Test
    void createTranslatesARepositorySkuConflict() {
        when(repository.findCategoryById(CatalogFixtures.DESKS)).thenReturn(Optional.of(DESKS));
        doThrow(new IllegalStateException("duplicate SKU index entry"))
                .when(repository).saveProduct(any(Product.class));
        ProductDetails details = ProductDetailsBuilder.aProductDetails().build();

        assertThatThrownBy(() -> service.create(details))
                .isInstanceOf(SkuConflictException.class)
                .hasMessage("SKU is already used by another product")
                .hasCauseInstanceOf(IllegalStateException.class);

        verify(repository).findCategoryById(CatalogFixtures.DESKS);
        verify(repository).saveProduct(any(Product.class));
        verifyNoMoreInteractions(repository);
    }

    @Test
    void updateLoadsThenSavesChangedDetailsAtTheNewClockInstant() {
        Product existing = ProductBuilder.anActiveProduct()
                .withSku("DSK-OLD-01")
                .withName("Old Desk")
                .withPrice("100.00")
                .build();
        clock.set(MutableClock.T1);
        when(repository.findProductById(existing.id())).thenReturn(Optional.of(existing));
        when(repository.findCategoryById(CatalogFixtures.STANDING_DESKS))
                .thenReturn(Optional.of(STANDING_DESKS));
        ProductDetails details = ProductDetailsBuilder.aProductDetails()
                .withSku("DSK-NEW-01")
                .withName("New Desk")
                .withPrice("149.50")
                .withCategoryId(CatalogFixtures.STANDING_DESKS)
                .build();

        Product changed = service.update(existing.id(), details);

        assertThat(changed.id()).isEqualTo(existing.id());
        assertThat(changed.status()).isEqualTo(PublicationStatus.ACTIVE);
        assertThat(changed.sku().value()).isEqualTo("DSK-NEW-01");
        assertThat(changed.name()).isEqualTo("New Desk");
        assertThat(changed.price().amount().toPlainString()).isEqualTo("149.50");
        assertThat(changed.categoryId()).isEqualTo(CatalogFixtures.STANDING_DESKS);
        assertThat(changed.createdAt()).isEqualTo(MutableClock.T0);
        assertThat(changed.updatedAt()).isEqualTo(MutableClock.T1);

        InOrder order = inOrder(repository);
        order.verify(repository).findProductById(existing.id());
        order.verify(repository).findCategoryById(CatalogFixtures.STANDING_DESKS);
        order.verify(repository).saveProduct(savedProduct.capture());
        verifyNoMoreInteractions(repository);
        assertThat(savedProduct.getValue()).isSameAs(changed);
    }

    @Test
    void updateRejectsAnArchivedProductBeforeLookingUpTheCategory() {
        Product archived = ProductBuilder.anArchivedProduct()
                .withSku("DSK-ARC-01")
                .build();
        clock.set(MutableClock.T1);
        when(repository.findProductById(archived.id())).thenReturn(Optional.of(archived));
        ProductDetails details = ProductDetailsBuilder.aProductDetails().build();

        assertThatThrownBy(() -> service.update(archived.id(), details))
                .isInstanceOf(ProductStateException.class)
                .hasMessageContaining("archived");

        verify(repository).findProductById(archived.id());
        verify(repository, never()).findCategoryById(any());
        verify(repository, never()).saveProduct(any());
        verifyNoMoreInteractions(repository);
    }

    @Test
    void updateRejectsAnUnknownCategoryWithoutSaving() {
        UUID unknown = UUID.randomUUID();
        Product existing = ProductBuilder.anActiveProduct().build();
        when(repository.findProductById(existing.id())).thenReturn(Optional.of(existing));
        when(repository.findCategoryById(unknown)).thenReturn(Optional.empty());
        ProductDetails details = ProductDetailsBuilder.aProductDetails()
                .withCategoryId(unknown)
                .build();

        assertThatThrownBy(() -> service.update(existing.id(), details))
                .isInstanceOf(CategoryNotFoundException.class)
                .hasMessageContaining(unknown.toString());

        verify(repository).findProductById(existing.id());
        verify(repository).findCategoryById(unknown);
        verify(repository, never()).saveProduct(any());
        verifyNoMoreInteractions(repository);
    }

    @Test
    void updateRejectsAMissingProduct() {
        UUID missing = UUID.randomUUID();
        when(repository.findProductById(missing)).thenReturn(Optional.empty());
        ProductDetails details = ProductDetailsBuilder.aProductDetails().build();

        assertThatThrownBy(() -> service.update(missing, details))
                .isInstanceOf(ProductNotFoundException.class)
                .hasMessageContaining(missing.toString());

        verify(repository).findProductById(missing);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void updateRejectsInvalidDomainDetailsWithoutSaving() {
        Product existing = ProductBuilder.anActiveProduct().build();
        when(repository.findProductById(existing.id())).thenReturn(Optional.of(existing));
        ProductDetails details = ProductDetailsBuilder.aProductDetails()
                .withName("Desk\u0007")
                .build();

        assertThatThrownBy(() -> service.update(existing.id(), details))
                .isInstanceOf(InvalidProductException.class)
                .hasMessageContaining("control characters");

        verify(repository).findProductById(existing.id());
        verify(repository, never()).findCategoryById(any());
        verify(repository, never()).saveProduct(any());
        verifyNoMoreInteractions(repository);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("allowedTransitions")
    void allowedTransitionsSaveAtTheCurrentClockInstant(
            String name, Product start, String action, PublicationStatus expected) {
        clock.set(MutableClock.T1);
        when(repository.findProductById(start.id())).thenReturn(Optional.of(start));

        Product changed = switch (action) {
            case "publish" -> service.publish(start.id());
            case "unpublish" -> service.unpublish(start.id());
            case "archive" -> service.archive(start.id());
            default -> throw new IllegalArgumentException(action);
        };

        assertThat(changed.id()).isEqualTo(start.id());
        assertThat(changed.status()).isEqualTo(expected);
        assertThat(changed.createdAt()).isEqualTo(MutableClock.T0);
        assertThat(changed.updatedAt()).isEqualTo(MutableClock.T1);
        verify(repository).findProductById(start.id());
        verify(repository).saveProduct(changed);
        verifyNoMoreInteractions(repository);
    }

    static Stream<Arguments> allowedTransitions() {
        return Stream.of(
                Arguments.of("draft to active", ProductBuilder.aDraftProduct()
                        .withSku("DSK-TRANS-01").build(), "publish", PublicationStatus.ACTIVE),
                Arguments.of("active to draft", ProductBuilder.anActiveProduct()
                        .withSku("DSK-TRANS-02").build(), "unpublish", PublicationStatus.DRAFT),
                Arguments.of("draft to archived", ProductBuilder.aDraftProduct()
                        .withSku("DSK-TRANS-03").build(), "archive", PublicationStatus.ARCHIVED),
                Arguments.of("active to archived", ProductBuilder.anActiveProduct()
                        .withSku("DSK-TRANS-04").build(), "archive", PublicationStatus.ARCHIVED));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("illegalTransitions")
    void illegalTransitionsThrowWithoutSaving(String name, Product start, String action) {
        clock.set(MutableClock.T1);
        when(repository.findProductById(start.id())).thenReturn(Optional.of(start));

        assertThatThrownBy(() -> {
            switch (action) {
                case "publish" -> service.publish(start.id());
                case "unpublish" -> service.unpublish(start.id());
                case "archive" -> service.archive(start.id());
                default -> throw new IllegalArgumentException(action);
            }
        }).isInstanceOf(ProductStateException.class);

        verify(repository).findProductById(start.id());
        verify(repository, never()).saveProduct(any());
        verifyNoMoreInteractions(repository);
    }

    static Stream<Arguments> illegalTransitions() {
        return Stream.of(
                Arguments.of("draft unpublish", ProductBuilder.aDraftProduct()
                        .withSku("DSK-ILLEGAL-01").build(), "unpublish"),
                Arguments.of("active publish", ProductBuilder.anActiveProduct()
                        .withSku("DSK-ILLEGAL-02").build(), "publish"),
                Arguments.of("archived publish", ProductBuilder.anArchivedProduct()
                        .withSku("DSK-ILLEGAL-03").build(), "publish"),
                Arguments.of("archived unpublish", ProductBuilder.anArchivedProduct()
                        .withSku("DSK-ILLEGAL-04").build(), "unpublish"),
                Arguments.of("archived archive", ProductBuilder.anArchivedProduct()
                        .withSku("DSK-ILLEGAL-05").build(), "archive"));
    }

    @Test
    void getReturnsTheStoredProduct() {
        Product product = ProductBuilder.anActiveProduct().build();
        when(repository.findProductById(product.id())).thenReturn(Optional.of(product));

        assertThat(service.get(product.id())).isSameAs(product);

        verify(repository).findProductById(product.id());
        verifyNoMoreInteractions(repository);
    }

    @Test
    void getRejectsAMissingProduct() {
        UUID missing = UUID.randomUUID();
        when(repository.findProductById(missing)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(missing))
                .isInstanceOf(ProductNotFoundException.class)
                .hasMessageContaining(missing.toString());

        verify(repository).findProductById(missing);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void rejectsNullCollaboratorsAndArgumentsWithoutTouchingTheRepository() {
        assertThatThrownBy(() -> new CatalogAdminService(null, clock))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("repository");
        assertThatThrownBy(() -> new CatalogAdminService(repository, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("clock");
        assertThatThrownBy(() -> service.get(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("product id");
        assertThatThrownBy(() -> service.create(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("details");
        assertThatThrownBy(() -> service.update(UUID.randomUUID(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("details");
        verifyNoInteractions(repository);
    }
}
