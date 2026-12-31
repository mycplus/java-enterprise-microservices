package com.mycplus.platform.product.application;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.domain.CategoryTree;
import com.mycplus.platform.product.domain.Product;
import com.mycplus.platform.product.domain.PublicationStatus;
import com.mycplus.platform.product.infrastructure.InMemoryCatalogRepository;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CatalogQueryServiceTest {

    private static final Product STANDING_DESK = CatalogFixtures.active(
            "DESK-001", "Standing Desk", "299.00", CatalogFixtures.STANDING_DESKS);
    private static final Product CORNER_DESK = CatalogFixtures.active(
            "DESK-002", "Corner Desk", "349.50", CatalogFixtures.CORNER_DESKS);
    private static final Product ELECTRIC_DESK = CatalogFixtures.active(
            "DESK-003", "Electric Standing Desk", "599.00",
            CatalogFixtures.ELECTRIC_STANDING_DESKS);
    private static final Product DESK_MAT = CatalogFixtures.active(
            "MAT-001", "Desk Mat", "29.00", CatalogFixtures.CORNER_DESKS);
    private static final Product OFFICE_CHAIR = CatalogFixtures.active(
            "CHAIR-001", "Office Chair", "149.00", CatalogFixtures.CHAIRS);
    private static final Product SIDE_TABLE = CatalogFixtures.active(
            "TABLE-001", "Side Table", "89.00", CatalogFixtures.CHAIRS);
    private static final Product DRAFT_LAMP = CatalogFixtures.draft(
            "LAMP-001", "Draft Lamp", "59.00", CatalogFixtures.SEATING);
    private static final Product ARCHIVED_DESK = CatalogFixtures.archived(
            "DESK-004", "Old Desk", "199.00", CatalogFixtures.STANDING_DESKS);

    private static final List<Product> PRODUCTS = List.of(
            STANDING_DESK, CORNER_DESK, ELECTRIC_DESK, DESK_MAT,
            OFFICE_CHAIR, SIDE_TABLE, DRAFT_LAMP, ARCHIVED_DESK);

    private final CatalogQueryService service = new CatalogQueryService(
            new InMemoryCatalogRepository(CatalogFixtures.categories(), PRODUCTS));

    private static List<String> names(Page<ProductWithCategory> page) {
        return page.content().stream().map(view -> view.product().name()).toList();
    }

    private static List<String> activeNamesByName() {
        return List.of(
                "Corner Desk", "Desk Mat", "Electric Standing Desk",
                "Office Chair", "Side Table", "Standing Desk");
    }

    @Test
    void searchReturnsOnlyActiveProductsSortedByName() {
        Page<ProductWithCategory> page = service.search(
                new ProductQuery(null, null, ProductSort.NAME_ASC, 0, 20));

        assertThat(names(page)).containsExactlyElementsOf(activeNamesByName());
        assertThat(page.content()).allMatch(
                view -> view.product().status() == PublicationStatus.ACTIVE);
        assertThat(page.content()).extracting(ProductWithCategory::product)
                .doesNotContain(DRAFT_LAMP, ARCHIVED_DESK);
        assertThat(page.content()).extracting(ProductWithCategory::categoryName)
                .contains("Corner Desks", "Chairs");
        assertThat(page.totalElements()).isEqualTo(6);
        assertThat(page.totalPages()).isEqualTo(1);
    }

    @Test
    void searchMatchesNameAndSkuIgnoringCaseAndOuterSpaces() {
        assertThat(names(service.search(
                new ProductQuery("  DESK ", null, ProductSort.NAME_ASC, 0, 20))))
                .containsExactly(
                        "Corner Desk", "Desk Mat", "Electric Standing Desk", "Standing Desk");
        assertThat(names(service.search(
                new ProductQuery("desk-002", null, ProductSort.NAME_ASC, 0, 20))))
                .containsExactly("Corner Desk");
        assertThat(names(service.search(
                new ProductQuery("mat", null, ProductSort.NAME_ASC, 0, 20))))
                .containsExactly("Desk Mat");
        assertThat(service.search(
                new ProductQuery("zzz", null, ProductSort.NAME_ASC, 0, 20)).content()).isEmpty();
    }

    @Test
    void categoryFilterIncludesDescendantsAndHidesOtherBranches() {
        Page<ProductWithCategory> desks = service.search(new ProductQuery(
                "", CatalogFixtures.DESKS, ProductSort.NAME_ASC, 0, 20));
        Page<ProductWithCategory> seating = service.search(new ProductQuery(
                "", CatalogFixtures.SEATING, ProductSort.NAME_ASC, 0, 20));
        Page<ProductWithCategory> unknown = service.search(new ProductQuery(
                "", UUID.randomUUID(), ProductSort.NAME_ASC, 0, 20));

        assertThat(names(desks)).containsExactly(
                "Corner Desk", "Desk Mat", "Electric Standing Desk", "Standing Desk");
        assertThat(names(seating)).containsExactly("Office Chair", "Side Table");
        assertThat(desks.content()).extracting(ProductWithCategory::product)
                .doesNotContain(OFFICE_CHAIR, SIDE_TABLE);
        assertThat(unknown.content()).isEmpty();
        assertThat(unknown.totalElements()).isZero();
        assertThat(unknown.totalPages()).isZero();
    }

    @Test
    void searchPagesThroughAllMatchesAndReportsTotals() {
        Page<ProductWithCategory> first = service.search(new ProductQuery(
                "", null, ProductSort.NAME_ASC, 0, 2));
        Page<ProductWithCategory> second = service.search(new ProductQuery(
                "", null, ProductSort.NAME_ASC, 1, 2));
        Page<ProductWithCategory> third = service.search(new ProductQuery(
                "", null, ProductSort.NAME_ASC, 2, 2));
        Page<ProductWithCategory> beyond = service.search(new ProductQuery(
                "", null, ProductSort.NAME_ASC, 3, 2));

        assertThat(names(first)).containsExactly("Corner Desk", "Desk Mat");
        assertThat(names(second)).containsExactly("Electric Standing Desk", "Office Chair");
        assertThat(names(third)).containsExactly("Side Table", "Standing Desk");
        assertThat(beyond.content()).isEmpty();
        assertThat(first.page()).isZero();
        assertThat(second.page()).isEqualTo(1);
        assertThat(beyond.page()).isEqualTo(3);
        assertThat(first.size()).isEqualTo(2);
        assertThat(first.totalElements()).isEqualTo(6);
        assertThat(beyond.totalElements()).isEqualTo(6);
        assertThat(first.totalPages()).isEqualTo(3);
        assertThat(beyond.totalPages()).isEqualTo(3);
    }

    @Test
    void appliesEverySortOrder() {
        assertThat(names(service.search(new ProductQuery(
                "", null, ProductSort.NAME_DESC, 0, 20))))
                .containsExactly(
                        "Standing Desk", "Side Table", "Office Chair",
                        "Electric Standing Desk", "Desk Mat", "Corner Desk");
        assertThat(names(service.search(new ProductQuery(
                "", null, ProductSort.PRICE_ASC, 0, 20))))
                .containsExactly(
                        "Desk Mat", "Side Table", "Office Chair",
                        "Standing Desk", "Corner Desk", "Electric Standing Desk");
        assertThat(names(service.search(new ProductQuery(
                "", null, ProductSort.PRICE_DESC, 0, 20))))
                .containsExactly(
                        "Electric Standing Desk", "Corner Desk", "Standing Desk",
                        "Office Chair", "Side Table", "Desk Mat");
    }

    @Test
    void groupsActiveProductsByCategoryInNameOrder() {
        Map<UUID, List<Product>> groups = service.activeProductsByCategory();

        assertThat(groups).hasSize(4);
        assertThat(groups.get(CatalogFixtures.CORNER_DESKS))
                .extracting(Product::name)
                .containsExactly("Corner Desk", "Desk Mat");
        assertThat(groups.get(CatalogFixtures.STANDING_DESKS))
                .extracting(Product::name)
                .containsExactly("Standing Desk");
        assertThat(groups.get(CatalogFixtures.ELECTRIC_STANDING_DESKS))
                .extracting(Product::name)
                .containsExactly("Electric Standing Desk");
        assertThat(groups.get(CatalogFixtures.CHAIRS))
                .extracting(Product::name)
                .containsExactly("Office Chair", "Side Table");
        assertThat(groups.values().stream().flatMap(List::stream))
                .doesNotContain(DRAFT_LAMP, ARCHIVED_DESK);
        assertThatThrownBy(() -> groups.put(CatalogFixtures.DESKS, List.of()))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> groups.get(CatalogFixtures.CHAIRS).add(OFFICE_CHAIR))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void findsOnlyActiveProductsById() {
        assertThat(service.findActiveProduct(STANDING_DESK.id())).get()
                .extracting(ProductWithCategory::product)
                .isEqualTo(STANDING_DESK);
        assertThat(service.findActiveProduct(DRAFT_LAMP.id())).isEmpty();
        assertThat(service.findActiveProduct(ARCHIVED_DESK.id())).isEmpty();
        assertThat(service.findActiveProduct(UUID.randomUUID())).isEmpty();
        assertThatThrownBy(() -> service.findActiveProduct(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("product id");
    }

    @Test
    void topPricedReturnsTheMostExpensiveActiveProducts() {
        assertThat(service.topPriced(3)).extracting(Product::name)
                .containsExactly("Electric Standing Desk", "Corner Desk", "Standing Desk");
        assertThat(service.topPriced(0)).isEmpty();
        assertThat(service.topPriced(20)).extracting(Product::name)
                .containsExactly(
                        "Electric Standing Desk", "Corner Desk", "Standing Desk",
                        "Office Chair", "Side Table", "Desk Mat");
        assertThat(service.topPriced(20)).doesNotContain(DRAFT_LAMP, ARCHIVED_DESK);
    }

    @Test
    void buildsTheCategoryTreeFromRepositoryData() {
        CategoryTree tree = service.categoryTree();

        assertThat(tree.roots()).extracting(category -> category.name())
                .containsExactly("Desks", "Seating");
        assertThat(tree.breadthFirst()).hasSize(6);
        assertThat(tree.depthFirst()).extracting(category -> category.name())
                .containsExactly(
                        "Desks", "Corner Desks", "Standing Desks",
                        "Electric Standing Desks", "Seating", "Chairs");
    }

    @Test
    void streamResultsMatchALoopReference() {
        List<Product> allProducts = new ArrayList<>(PRODUCTS);
        List<UUID> desksSubtree = List.of(
                CatalogFixtures.DESKS,
                CatalogFixtures.CORNER_DESKS,
                CatalogFixtures.STANDING_DESKS,
                CatalogFixtures.ELECTRIC_STANDING_DESKS);

        List<Product> expectedSearch = new ArrayList<>();
        for (Product product : allProducts) {
            if (product.status() == PublicationStatus.ACTIVE
                    && desksSubtree.contains(product.categoryId())
                    && (product.name().toLowerCase(Locale.ROOT).contains("desk")
                            || product.sku().value().toLowerCase(Locale.ROOT).contains("desk"))) {
                expectedSearch.add(product);
            }
        }
        expectedSearch.sort(ProductSort.PRICE_DESC.comparator());
        ProductQuery query = new ProductQuery(
                "desk", CatalogFixtures.DESKS, ProductSort.PRICE_DESC, 0, 20);
        assertThat(service.search(query).content()).extracting(ProductWithCategory::product)
                .containsExactlyElementsOf(expectedSearch);

        List<Product> active = new ArrayList<>();
        for (Product product : allProducts) {
            if (product.status() == PublicationStatus.ACTIVE) {
                active.add(product);
            }
        }
        active.sort(ProductSort.NAME_ASC.comparator());
        Map<UUID, List<Product>> expectedGroups = new HashMap<>();
        for (Product product : active) {
            expectedGroups.computeIfAbsent(product.categoryId(), key -> new ArrayList<>())
                    .add(product);
        }
        assertThat(service.activeProductsByCategory()).hasSize(expectedGroups.size());
        expectedGroups.forEach((categoryId, products) ->
                assertThat(service.activeProductsByCategory().get(categoryId))
                        .containsExactlyElementsOf(products));
    }

    @Test
    void rejectsANullRepositoryAndANullQuery() {
        assertThatThrownBy(() -> new CatalogQueryService(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("repository");
        assertThatThrownBy(() -> service.search(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("query");
    }
}
