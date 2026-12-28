package com.mycplus.platform.product.domain;

import com.mycplus.platform.product.CatalogFixtures;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CategoryTreeTest {

    private static List<String> names(List<Category> categories) {
        return categories.stream().map(Category::name).toList();
    }

    @Test
    void ordersRootsAndSiblingsByCaseInsensitiveNameThenId() {
        CategoryTree tree = new CategoryTree(CatalogFixtures.categories());

        assertThat(names(tree.roots())).containsExactly("Desks", "Seating");
        assertThat(names(tree.childrenOf(CatalogFixtures.DESKS)))
                .containsExactly("Corner Desks", "Standing Desks");
        assertThat(names(tree.childrenOf(CatalogFixtures.STANDING_DESKS)))
                .containsExactly("Electric Standing Desks");
        assertThat(names(tree.childrenOf(CatalogFixtures.SEATING))).containsExactly("Chairs");
    }

    @Test
    void breadthFirstVisitsLevelsFromLeftToRight() {
        CategoryTree tree = new CategoryTree(CatalogFixtures.categories());

        assertThat(names(tree.breadthFirst())).containsExactly(
                "Desks", "Seating", "Corner Desks", "Standing Desks",
                "Chairs", "Electric Standing Desks");
        assertThat(tree.breadthFirst()).extracting(Category::id).containsExactly(
                CatalogFixtures.DESKS,
                CatalogFixtures.SEATING,
                CatalogFixtures.CORNER_DESKS,
                CatalogFixtures.STANDING_DESKS,
                CatalogFixtures.CHAIRS,
                CatalogFixtures.ELECTRIC_STANDING_DESKS);
    }

    @Test
    void depthFirstFollowsEachBranchBeforeTheNextRoot() {
        CategoryTree tree = new CategoryTree(CatalogFixtures.categories());

        assertThat(names(tree.depthFirst())).containsExactly(
                "Desks", "Corner Desks", "Standing Desks",
                "Electric Standing Desks", "Seating", "Chairs");
        assertThat(tree.depthFirst()).extracting(Category::id).containsExactly(
                CatalogFixtures.DESKS,
                CatalogFixtures.CORNER_DESKS,
                CatalogFixtures.STANDING_DESKS,
                CatalogFixtures.ELECTRIC_STANDING_DESKS,
                CatalogFixtures.SEATING,
                CatalogFixtures.CHAIRS);
    }

    @Test
    void printsBothTraversalOrders() {
        CategoryTree tree = new CategoryTree(CatalogFixtures.categories());

        System.out.println("Breadth-first: " + String.join(", ", names(tree.breadthFirst())));
        System.out.println("Depth-first: " + String.join(", ", names(tree.depthFirst())));

        assertThat(tree.breadthFirst()).hasSize(6);
        assertThat(tree.depthFirst()).hasSize(6);
    }

    @Test
    void equalNamesAreOrderedById() {
        UUID low = UUID.fromString("00000000-0000-0000-0000-000000000010");
        UUID high = UUID.fromString("00000000-0000-0000-0000-000000000020");
        CategoryTree tree = new CategoryTree(List.of(
                new Category(high, "Desks", null),
                new Category(low, "desks", null)));

        assertThat(tree.roots()).extracting(Category::id).containsExactly(low, high);
    }

    @Test
    void acceptsAnEmptyTreeAndReportsUnknownChildrenAsEmpty() {
        CategoryTree tree = new CategoryTree(List.of());
        UUID unknown = UUID.randomUUID();

        assertThat(tree.roots()).isEmpty();
        assertThat(tree.breadthFirst()).isEmpty();
        assertThat(tree.depthFirst()).isEmpty();
        assertThat(tree.findById(unknown)).isEmpty();
        assertThat(tree.childrenOf(unknown)).isEmpty();
        assertThat(tree.subtreeIds(unknown)).isEmpty();
    }

    @Test
    void findsCategoriesAndTheirSubtrees() {
        CategoryTree tree = new CategoryTree(CatalogFixtures.categories());

        assertThat(tree.findById(CatalogFixtures.STANDING_DESKS))
                .get()
                .extracting(Category::name)
                .isEqualTo("Standing Desks");
        assertThat(tree.childrenOf(CatalogFixtures.CORNER_DESKS)).isEmpty();
        assertThat(tree.subtreeIds(CatalogFixtures.DESKS)).containsExactlyInAnyOrder(
                CatalogFixtures.DESKS,
                CatalogFixtures.CORNER_DESKS,
                CatalogFixtures.STANDING_DESKS,
                CatalogFixtures.ELECTRIC_STANDING_DESKS);
        assertThat(tree.subtreeIds(CatalogFixtures.CHAIRS))
                .containsExactly(CatalogFixtures.CHAIRS);
    }

    @Test
    void rejectsADuplicateCategoryId() {
        List<Category> categories = new ArrayList<>();
        categories.add(new Category(CatalogFixtures.DESKS, "Desks", null));
        categories.add(new Category(CatalogFixtures.DESKS, "Work Desks", null));

        assertThatThrownBy(() -> new CategoryTree(categories))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("duplicate category id");
    }

    @Test
    void rejectsAMissingParent() {
        Category orphan = new Category(CatalogFixtures.DESKS, "Desks", UUID.randomUUID());

        assertThatThrownBy(() -> new CategoryTree(List.of(orphan)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("missing parent");
    }

    @Test
    void rejectsATwoNodeCycle() {
        Category desks = new Category(CatalogFixtures.DESKS, "Desks", CatalogFixtures.STANDING_DESKS);
        Category standing = new Category(
                CatalogFixtures.STANDING_DESKS, "Standing Desks", CatalogFixtures.DESKS);

        assertThatThrownBy(() -> new CategoryTree(List.of(desks, standing)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cycle");
    }

    @Test
    void rejectsALongerCycleWithATailLeadingIntoIt() {
        Category tail = new Category(
                CatalogFixtures.SEATING, "Seating", CatalogFixtures.CORNER_DESKS);
        Category corner = new Category(
                CatalogFixtures.CORNER_DESKS, "Corner Desks", CatalogFixtures.STANDING_DESKS);
        Category standing = new Category(
                CatalogFixtures.STANDING_DESKS, "Standing Desks",
                CatalogFixtures.ELECTRIC_STANDING_DESKS);
        Category electric = new Category(
                CatalogFixtures.ELECTRIC_STANDING_DESKS, "Electric Standing Desks",
                CatalogFixtures.CORNER_DESKS);

        assertThatThrownBy(() -> new CategoryTree(List.of(tail, corner, standing, electric)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cycle");
    }

    @Test
    void rejectsNullInputs() {
        assertThatThrownBy(() -> new CategoryTree(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("categories");

        List<Category> withNull = new ArrayList<>();
        withNull.add(null);
        assertThatThrownBy(() -> new CategoryTree(withNull))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("category");

        CategoryTree tree = new CategoryTree(CatalogFixtures.categories());
        assertThatThrownBy(() -> tree.findById(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> tree.childrenOf(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> tree.subtreeIds(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void returnedCollectionsAreSnapshots() {
        List<Category> input = new ArrayList<>(CatalogFixtures.categories());
        CategoryTree tree = new CategoryTree(input);
        input.clear();

        assertThat(tree.breadthFirst()).hasSize(6);
        assertThat(tree.roots()).hasSize(2);
        assertThat(tree.childrenOf(CatalogFixtures.DESKS)).hasSize(2);
        assertThat(tree.subtreeIds(CatalogFixtures.SEATING))
                .isEqualTo(Set.of(CatalogFixtures.SEATING, CatalogFixtures.CHAIRS));

        assertThatThrownBy(() -> tree.roots().add(tree.roots().getFirst()))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> tree.breadthFirst().add(tree.roots().getFirst()))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> tree.childrenOf(CatalogFixtures.DESKS).clear())
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> tree.subtreeIds(CatalogFixtures.DESKS).clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
