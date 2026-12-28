package com.mycplus.platform.product.domain;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CategoryTest {

    @Test
    void acceptsARootAndAChild() {
        UUID rootId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();
        Category root = new Category(rootId, "  Desks  ", null);
        Category child = new Category(childId, "Standing desks", rootId);

        assertThat(root.name()).isEqualTo("Desks");
        assertThat(root.parentId()).isNull();
        assertThat(child.parentId()).isEqualTo(rootId);
        assertThat(new Category(UUID.randomUUID(), "A", null).name()).isEqualTo("A");
        assertThat(new Category(UUID.randomUUID(), "A".repeat(80), null).name()).hasSize(80);
    }

    @Test
    void rejectsInvalidNames() {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> new Category(id, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
        assertThatThrownBy(() -> new Category(id, "   ", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
        assertThatThrownBy(() -> new Category(id, "A".repeat(81), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at most 80");
        assertThatThrownBy(() -> new Category(id, "Desks\nSale", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("control characters");
    }

    @Test
    void rejectsANullIdAndASelfParent() {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> new Category(null, "Desks", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("category id");
        assertThatThrownBy(() -> new Category(id, "Desks", id))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("own parent");
    }

    @Test
    void equalityUsesTheCategoryId() {
        UUID id = UUID.randomUUID();
        UUID parentId = UUID.randomUUID();
        Category original = new Category(id, "Desks", parentId);
        Category renamed = new Category(id, "Work desks", parentId);
        Category other = new Category(UUID.randomUUID(), "Desks", parentId);

        assertThat(renamed).isEqualTo(original);
        assertThat(renamed.hashCode()).isEqualTo(original.hashCode());
        assertThat(other).isNotEqualTo(original);
    }
}
