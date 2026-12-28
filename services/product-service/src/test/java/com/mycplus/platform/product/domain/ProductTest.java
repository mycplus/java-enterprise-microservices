package com.mycplus.platform.product.domain;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductTest {

    private final Sku sku = new Sku("DESK-001");
    private final Money price = Money.usd("299.00");
    private final UUID categoryId = UUID.randomUUID();

    @Test
    void newProductStartsAsADraftWithIdentity() {
        Product product = Product.create(new Sku("DESK-001"), "  Standing Desk  ", price, categoryId);

        assertThat(product.id()).isNotNull();
        assertThat(product.sku()).isEqualTo(sku);
        assertThat(product.name()).isEqualTo("Standing Desk");
        assertThat(product.price()).isEqualTo(price);
        assertThat(product.categoryId()).isEqualTo(categoryId);
        assertThat(product.status()).isEqualTo(PublicationStatus.DRAFT);
    }

    @Test
    void createRejectsInvalidFields() {
        assertThatThrownBy(() -> Product.create(null, "Standing Desk", price, categoryId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SKU");
        assertThatThrownBy(() -> Product.create(sku, null, price, categoryId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
        assertThatThrownBy(() -> Product.create(sku, "   ", price, categoryId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
        assertThatThrownBy(() -> Product.create(sku, "A", Money.usd("0.00"), categoryId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("price");
        assertThatThrownBy(() -> Product.create(sku, "Standing Desk", null, categoryId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("price");
        assertThatThrownBy(() -> Product.create(sku, "Standing Desk", price, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("category id");
    }

    @Test
    void productNameIsTrimmedAndBounded() {
        assertThat(Product.create(sku, "A", price, categoryId).name()).isEqualTo("A");
        assertThat(Product.create(sku, "A".repeat(120), price, categoryId).name()).hasSize(120);

        assertThatThrownBy(() -> Product.create(sku, "A".repeat(121), price, categoryId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at most 120");
        assertThatThrownBy(() -> Product.create(sku, "Desk\nSale", price, categoryId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("control characters");
    }

    @Test
    void withDetailsUpdatesAllEditableFieldsAndPreservesIdentityAndStatus() {
        UUID newCategoryId = UUID.randomUUID();
        Product active = Product.create(sku, "Standing Desk", price, categoryId).publish();

        Product changed = active.withDetails(
                new Sku("DESK-002"), "Corner Desk", Money.usd("349.50"), newCategoryId);

        assertThat(changed.id()).isEqualTo(active.id());
        assertThat(changed.status()).isEqualTo(PublicationStatus.ACTIVE);
        assertThat(changed.sku()).isEqualTo(new Sku("DESK-002"));
        assertThat(changed.name()).isEqualTo("Corner Desk");
        assertThat(changed.price()).isEqualTo(Money.usd("349.50"));
        assertThat(changed.categoryId()).isEqualTo(newCategoryId);
        assertThat(changed).isEqualTo(active);
        assertThat(changed.hashCode()).isEqualTo(active.hashCode());
        assertThat(active.sku()).isEqualTo(sku);
        assertThat(active.name()).isEqualTo("Standing Desk");
        assertThat(active.price()).isEqualTo(price);
    }

    @Test
    void withDetailsRejectsInvalidValuesAndLeavesTheOriginalUnchanged() {
        Product draft = Product.create(sku, "Standing Desk", price, categoryId);

        assertThatThrownBy(() -> draft.withDetails(new Sku("desk-002"), "Corner Desk", price, categoryId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SKU");
        assertThatThrownBy(() -> draft.withDetails(sku, " ", price, categoryId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
        assertThatThrownBy(() -> draft.withDetails(sku, "Corner Desk", Money.usd("0.00"), categoryId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("price");
        assertThat(draft.sku()).isEqualTo(sku);
        assertThat(draft.name()).isEqualTo("Standing Desk");
        assertThat(draft.status()).isEqualTo(PublicationStatus.DRAFT);
    }

    @Test
    void draftCanBePublishedOrArchivedAndAnActiveProductCanBeUnpublished() {
        Product draft = Product.create(sku, "Standing Desk", price, categoryId);
        Product published = draft.publish();
        Product unpublished = published.unpublish();

        assertThat(published.status()).isEqualTo(PublicationStatus.ACTIVE);
        assertThat(published.id()).isEqualTo(draft.id());
        assertThat(unpublished.status()).isEqualTo(PublicationStatus.DRAFT);
        assertThat(unpublished.id()).isEqualTo(draft.id());
        assertThat(draft.status()).isEqualTo(PublicationStatus.DRAFT);
        assertThat(draft.archive().status()).isEqualTo(PublicationStatus.ARCHIVED);
        assertThat(published.archive().status()).isEqualTo(PublicationStatus.ARCHIVED);
    }

    @Test
    void invalidStatusChangesAreRejectedWithoutChangingTheOriginal() {
        Product draft = Product.create(sku, "Standing Desk", price, categoryId);
        Product active = draft.publish();
        Product archived = active.archive();

        assertThatThrownBy(draft::unpublish)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DRAFT to DRAFT");
        assertThatThrownBy(active::publish)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ACTIVE to ACTIVE");
        assertThatThrownBy(archived::publish)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ARCHIVED to ACTIVE");
        assertThatThrownBy(archived::unpublish)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ARCHIVED to DRAFT");
        assertThatThrownBy(archived::archive)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ARCHIVED to ARCHIVED");

        assertThat(draft.status()).isEqualTo(PublicationStatus.DRAFT);
        assertThat(active.status()).isEqualTo(PublicationStatus.ACTIVE);
        assertThat(archived.status()).isEqualTo(PublicationStatus.ARCHIVED);
    }

    @Test
    void archivedProductIsReadOnly() {
        Product archived = Product.create(sku, "Standing Desk", price, categoryId).publish().archive();

        assertThatThrownBy(() -> archived.withDetails(
                new Sku("DESK-002"), "Corner Desk", Money.usd("349.50"), UUID.randomUUID()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("archived");
        assertThat(archived.sku()).isEqualTo(sku);
        assertThat(archived.name()).isEqualTo("Standing Desk");
    }

    @Test
    void equalityUsesTheProductIdAcrossChanges() {
        Product original = Product.create(new Sku("DESK-001"), "Standing Desk", price, categoryId);
        Product sameIdentity = original.withDetails(
                new Sku("DESK-002"), "Corner Desk", Money.usd("349.50"), UUID.randomUUID());
        Product other = Product.create(new Sku("DESK-001"), "Standing Desk", price, categoryId);

        assertThat(sameIdentity).isEqualTo(original);
        assertThat(sameIdentity.hashCode()).isEqualTo(original.hashCode());
        assertThat(other).isNotEqualTo(original);
        assertThat(other.id()).isNotEqualTo(original.id());
    }
}
