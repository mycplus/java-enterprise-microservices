package com.mycplus.platform.product.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductTest {

    private static final Instant T0 = Instant.parse("2026-01-15T09:30:00Z");
    private static final Instant T1 = Instant.parse("2026-01-15T10:45:00Z");
    private static final Instant T2 = Instant.parse("2026-01-15T12:00:00Z");

    private final Sku sku = new Sku("DESK-001");
    private final Money price = Money.usd("299.00");
    private final UUID categoryId = UUID.randomUUID();

    @Test
    void newProductStartsAsADraftWithIdentity() {
        Product product = Product.create(
                new Sku("DESK-001"), "  Standing Desk  ", price, categoryId, T0);

        assertThat(product.id()).isNotNull();
        assertThat(product.sku()).isEqualTo(sku);
        assertThat(product.name()).isEqualTo("Standing Desk");
        assertThat(product.price()).isEqualTo(price);
        assertThat(product.categoryId()).isEqualTo(categoryId);
        assertThat(product.status()).isEqualTo(PublicationStatus.DRAFT);
        assertThat(product.createdAt()).isEqualTo(T0);
        assertThat(product.updatedAt()).isEqualTo(T0);
    }

    @Test
    void createRejectsInvalidFields() {
        assertThatThrownBy(() -> Product.create(null, "Standing Desk", price, categoryId, T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SKU");
        assertThatThrownBy(() -> Product.create(sku, null, price, categoryId, T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
        assertThatThrownBy(() -> Product.create(sku, "   ", price, categoryId, T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
        assertThatThrownBy(() -> Product.create(sku, "A", Money.usd("0.00"), categoryId, T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("price");
        assertThatThrownBy(() -> Product.create(sku, "Standing Desk", null, categoryId, T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("price");
        assertThatThrownBy(() -> Product.create(sku, "Standing Desk", price, null, T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("category id");
    }

    @Test
    void rejectsNullCreationAndUpdateInstants() {
        assertThatThrownBy(() -> Product.create(sku, "Standing Desk", price, categoryId, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("created time");

        Product draft = Product.create(sku, "Standing Desk", price, categoryId, T0);
        assertThatThrownBy(() -> draft.withDetails(sku, "Corner Desk", price, categoryId, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("updated time");
        assertThatThrownBy(() -> draft.publish(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("updated time");
        assertThat(draft.status()).isEqualTo(PublicationStatus.DRAFT);
    }

    @Test
    void productNameIsTrimmedAndBounded() {
        assertThat(Product.create(sku, "A", price, categoryId, T0).name()).isEqualTo("A");
        assertThat(Product.create(sku, "A".repeat(120), price, categoryId, T0).name()).hasSize(120);

        assertThatThrownBy(() -> Product.create(sku, "A".repeat(121), price, categoryId, T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at most 120");
        assertThatThrownBy(() -> Product.create(sku, "Desk\nSale", price, categoryId, T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("control characters");
    }

    @Test
    void withDetailsUpdatesAllEditableFieldsAndPreservesIdentityAndStatus() {
        UUID newCategoryId = UUID.randomUUID();
        Product active = Product.create(sku, "Standing Desk", price, categoryId, T0).publish(T0);

        Product changed = active.withDetails(
                new Sku("DESK-002"), "Corner Desk", Money.usd("349.50"), newCategoryId, T1);

        assertThat(changed.id()).isEqualTo(active.id());
        assertThat(changed.status()).isEqualTo(PublicationStatus.ACTIVE);
        assertThat(changed.sku()).isEqualTo(new Sku("DESK-002"));
        assertThat(changed.name()).isEqualTo("Corner Desk");
        assertThat(changed.price()).isEqualTo(Money.usd("349.50"));
        assertThat(changed.categoryId()).isEqualTo(newCategoryId);
        assertThat(changed.createdAt()).isEqualTo(T0);
        assertThat(changed.updatedAt()).isEqualTo(T1);
        assertThat(changed).isEqualTo(active);
        assertThat(changed.hashCode()).isEqualTo(active.hashCode());
        assertThat(active.sku()).isEqualTo(sku);
        assertThat(active.name()).isEqualTo("Standing Desk");
        assertThat(active.price()).isEqualTo(price);
        assertThat(active.updatedAt()).isEqualTo(T0);
    }

    @Test
    void withDetailsRejectsInvalidValuesAndLeavesTheOriginalUnchanged() {
        Product draft = Product.create(sku, "Standing Desk", price, categoryId, T0);

        assertThatThrownBy(() -> draft.withDetails(
                new Sku("desk-002"), "Corner Desk", price, categoryId, T1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SKU");
        assertThatThrownBy(() -> draft.withDetails(sku, " ", price, categoryId, T1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
        assertThatThrownBy(() -> draft.withDetails(
                sku, "Corner Desk", Money.usd("0.00"), categoryId, T1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("price");
        assertThat(draft.sku()).isEqualTo(sku);
        assertThat(draft.name()).isEqualTo("Standing Desk");
        assertThat(draft.status()).isEqualTo(PublicationStatus.DRAFT);
        assertThat(draft.createdAt()).isEqualTo(T0);
        assertThat(draft.updatedAt()).isEqualTo(T0);
    }

    @Test
    void draftCanBePublishedOrArchivedAndAnActiveProductCanBeUnpublished() {
        Product draft = Product.create(sku, "Standing Desk", price, categoryId, T0);
        Product published = draft.publish(T1);
        Product unpublished = published.unpublish(T2);

        assertThat(published.status()).isEqualTo(PublicationStatus.ACTIVE);
        assertThat(published.id()).isEqualTo(draft.id());
        assertThat(published.createdAt()).isEqualTo(T0);
        assertThat(published.updatedAt()).isEqualTo(T1);
        assertThat(unpublished.status()).isEqualTo(PublicationStatus.DRAFT);
        assertThat(unpublished.id()).isEqualTo(draft.id());
        assertThat(unpublished.createdAt()).isEqualTo(T0);
        assertThat(unpublished.updatedAt()).isEqualTo(T2);
        assertThat(draft.status()).isEqualTo(PublicationStatus.DRAFT);
        assertThat(draft.archive(T1).status()).isEqualTo(PublicationStatus.ARCHIVED);
        assertThat(published.archive(T2).status()).isEqualTo(PublicationStatus.ARCHIVED);
    }

    @Test
    void invalidStatusChangesAreRejectedWithoutChangingTheOriginal() {
        Product draft = Product.create(sku, "Standing Desk", price, categoryId, T0);
        Product active = draft.publish(T0);
        Product archived = active.archive(T0);

        assertThatThrownBy(() -> draft.unpublish(T1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DRAFT to DRAFT");
        assertThatThrownBy(() -> active.publish(T1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ACTIVE to ACTIVE");
        assertThatThrownBy(() -> archived.publish(T1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ARCHIVED to ACTIVE");
        assertThatThrownBy(() -> archived.unpublish(T1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ARCHIVED to DRAFT");
        assertThatThrownBy(() -> archived.archive(T1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ARCHIVED to ARCHIVED");

        assertThat(draft.status()).isEqualTo(PublicationStatus.DRAFT);
        assertThat(draft.updatedAt()).isEqualTo(T0);
        assertThat(active.status()).isEqualTo(PublicationStatus.ACTIVE);
        assertThat(active.updatedAt()).isEqualTo(T0);
        assertThat(archived.status()).isEqualTo(PublicationStatus.ARCHIVED);
        assertThat(archived.updatedAt()).isEqualTo(T0);
    }

    @Test
    void archivedProductIsReadOnly() {
        Product archived = Product.create(sku, "Standing Desk", price, categoryId, T0)
                .publish(T0)
                .archive(T1);

        assertThatThrownBy(() -> archived.withDetails(
                new Sku("DESK-002"), "Corner Desk", Money.usd("349.50"), UUID.randomUUID(), T2))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("archived");
        assertThat(archived.sku()).isEqualTo(sku);
        assertThat(archived.name()).isEqualTo("Standing Desk");
        assertThat(archived.createdAt()).isEqualTo(T0);
        assertThat(archived.updatedAt()).isEqualTo(T1);
    }

    @Test
    void creationInstantStaysFixedWhileEveryChangeAdvancesUpdateTime() {
        Product draft = Product.create(sku, "Standing Desk", price, categoryId, T0);
        Product edited = draft.withDetails(
                new Sku("DESK-002"), "Corner Desk", Money.usd("349.50"), categoryId, T1);
        Product published = edited.publish(T2);
        Product archived = published.archive(Instant.parse("2026-01-15T13:00:00Z"));

        assertThat(edited.createdAt()).isEqualTo(T0);
        assertThat(edited.updatedAt()).isEqualTo(T1);
        assertThat(published.createdAt()).isEqualTo(T0);
        assertThat(published.updatedAt()).isEqualTo(T2);
        assertThat(archived.createdAt()).isEqualTo(T0);
        assertThat(archived.updatedAt()).isEqualTo(Instant.parse("2026-01-15T13:00:00Z"));
        assertThat(draft.updatedAt()).isEqualTo(T0);
    }

    @Test
    void equalityUsesTheProductIdAcrossChanges() {
        Product original = Product.create(
                new Sku("DESK-001"), "Standing Desk", price, categoryId, T0);
        Product sameIdentity = original.withDetails(
                new Sku("DESK-002"), "Corner Desk", Money.usd("349.50"), UUID.randomUUID(), T1);
        Product other = Product.create(
                new Sku("DESK-001"), "Standing Desk", price, categoryId, T0);

        assertThat(sameIdentity).isEqualTo(original);
        assertThat(sameIdentity.hashCode()).isEqualTo(original.hashCode());
        assertThat(other).isNotEqualTo(original);
        assertThat(other.id()).isNotEqualTo(original.id());
    }
}
