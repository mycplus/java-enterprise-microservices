package com.mycplus.platform.product.infrastructure;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.domain.Category;
import com.mycplus.platform.product.domain.Money;
import com.mycplus.platform.product.domain.Product;
import com.mycplus.platform.product.domain.Sku;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InMemoryCatalogRepositoryTest {

    private static InMemoryCatalogRepository emptyCatalog() {
        return new InMemoryCatalogRepository(CatalogFixtures.categories(), List.of());
    }

    @Test
    void seedsProductsAndCategories() {
        Product desk = CatalogFixtures.active(
                "REPO-001", "Standing Desk", "299.00", CatalogFixtures.STANDING_DESKS);
        Product mat = CatalogFixtures.active(
                "REPO-002", "Desk Mat", "29.00", CatalogFixtures.CORNER_DESKS);
        InMemoryCatalogRepository repository = new InMemoryCatalogRepository(
                CatalogFixtures.categories(), List.of(desk, mat));

        assertThat(repository.findProductById(desk.id())).get().isEqualTo(desk);
        assertThat(repository.findProductById(mat.id())).get().isEqualTo(mat);
        assertThat(repository.findAllProducts()).containsExactlyInAnyOrder(desk, mat);
        assertThat(repository.findCategoryById(CatalogFixtures.STANDING_DESKS))
                .get()
                .extracting(Category::name)
                .isEqualTo("Standing Desks");
        assertThat(repository.findAllCategories()).extracting(Category::name)
                .containsExactly(
                        "Desks", "Corner Desks", "Standing Desks",
                        "Electric Standing Desks", "Seating", "Chairs");
        assertThat(repository.findProductById(UUID.randomUUID())).isEmpty();
        assertThat(repository.findCategoryById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void savesANewProduct() {
        InMemoryCatalogRepository repository = emptyCatalog();
        Product desk = CatalogFixtures.active(
                "REPO-001", "Standing Desk", "299.00", CatalogFixtures.STANDING_DESKS);

        repository.saveProduct(desk);

        assertThat(repository.findProductById(desk.id())).get().isEqualTo(desk);
        assertThat(repository.findAllProducts()).containsExactly(desk);
    }

    @Test
    void replacesAProductByIdAndReleasesItsOldSku() {
        InMemoryCatalogRepository repository = emptyCatalog();
        Product original = CatalogFixtures.active(
                "REPO-001", "Standing Desk", "299.00", CatalogFixtures.STANDING_DESKS);
        repository.saveProduct(original);

        Product renamed = original.withDetails(
                original.sku(), "Standing Desk Pro", Money.usd("349.00"),
                CatalogFixtures.STANDING_DESKS, CatalogFixtures.FIXED_TIME);
        repository.saveProduct(renamed);
        assertThat(repository.findAllProducts()).hasSize(1);
        assertThat(repository.findProductById(original.id())).get()
                .extracting(Product::name).isEqualTo("Standing Desk Pro");

        Product resku = renamed.withDetails(
                new Sku("REPO-002"), "Standing Desk Pro", Money.usd("349.00"),
                CatalogFixtures.STANDING_DESKS, CatalogFixtures.FIXED_TIME);
        repository.saveProduct(resku);
        assertThat(repository.findAllProducts()).hasSize(1);
        assertThat(repository.findProductById(original.id())).get()
                .extracting(product -> product.sku().value()).isEqualTo("REPO-002");

        Product oldSkuReused = CatalogFixtures.active(
                "REPO-001", "Second Desk", "199.00", CatalogFixtures.STANDING_DESKS);
        repository.saveProduct(oldSkuReused);
        assertThat(repository.findAllProducts()).hasSize(2);
        assertThat(repository.findProductById(oldSkuReused.id())).get().isEqualTo(oldSkuReused);
    }

    @Test
    void rejectsASkuOwnedByAnotherProduct() {
        InMemoryCatalogRepository repository = emptyCatalog();
        Product first = CatalogFixtures.active(
                "REPO-001", "Standing Desk", "299.00", CatalogFixtures.STANDING_DESKS);
        Product second = CatalogFixtures.active(
                "REPO-001", "Corner Desk", "349.00", CatalogFixtures.CORNER_DESKS);
        repository.saveProduct(first);

        assertThatThrownBy(() -> repository.saveProduct(second))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("REPO-001")
                .hasMessageContaining(first.id().toString());
        assertThat(repository.findAllProducts()).containsExactly(first);
        assertThat(repository.findProductById(second.id())).isEmpty();
    }

    @Test
    void rejectsAReplacementThatTakesAnotherProductsSkuAndKeepsBothProducts() {
        InMemoryCatalogRepository repository = emptyCatalog();
        Product first = CatalogFixtures.active(
                "REPO-001", "Standing Desk", "299.00", CatalogFixtures.STANDING_DESKS);
        Product second = CatalogFixtures.active(
                "REPO-002", "Corner Desk", "349.00", CatalogFixtures.CORNER_DESKS);
        repository.saveProduct(first);
        repository.saveProduct(second);

        Product conflict = second.withDetails(
                first.sku(), "Corner Desk", Money.usd("349.00"), CatalogFixtures.CORNER_DESKS,
                CatalogFixtures.FIXED_TIME);
        assertThatThrownBy(() -> repository.saveProduct(conflict))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("REPO-001")
                .hasMessageContaining(first.id().toString());

        assertThat(repository.findAllProducts()).containsExactlyInAnyOrder(first, second);
        assertThat(repository.findProductById(second.id())).get()
                .extracting(product -> product.sku().value()).isEqualTo("REPO-002");
    }

    @Test
    void rejectsAProductWhoseCategoryDoesNotExistWithoutClaimingItsSku() {
        InMemoryCatalogRepository repository = emptyCatalog();
        Product missingCategory = CatalogFixtures.active(
                "REPO-001", "Standing Desk", "299.00", UUID.randomUUID());

        assertThatThrownBy(() -> repository.saveProduct(missingCategory))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not exist");
        assertThat(repository.findAllProducts()).isEmpty();

        Product valid = CatalogFixtures.active(
                "REPO-001", "Standing Desk", "299.00", CatalogFixtures.STANDING_DESKS);
        repository.saveProduct(valid);
        assertThat(repository.findProductById(valid.id())).get().isEqualTo(valid);
    }

    @Test
    void rejectsNullProductsAndNullLookupIds() {
        InMemoryCatalogRepository repository = emptyCatalog();

        assertThatThrownBy(() -> repository.saveProduct(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("product");
        assertThatThrownBy(() -> repository.findProductById(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("product id");
        assertThatThrownBy(() -> repository.findCategoryById(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("category id");
    }

    @Test
    void rejectsBadSeedData() {
        assertThatThrownBy(() -> new InMemoryCatalogRepository(null, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("categories");
        assertThatThrownBy(() -> new InMemoryCatalogRepository(CatalogFixtures.categories(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("products");

        Category desks = new Category(
                CatalogFixtures.DESKS, "Desks", CatalogFixtures.STANDING_DESKS);
        Category standing = new Category(
                CatalogFixtures.STANDING_DESKS, "Standing Desks", CatalogFixtures.DESKS);
        assertThatThrownBy(() -> new InMemoryCatalogRepository(
                List.of(desks, standing), List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cycle");

        Product first = CatalogFixtures.active(
                "REPO-001", "Standing Desk", "299.00", CatalogFixtures.STANDING_DESKS);
        Product second = CatalogFixtures.active(
                "REPO-001", "Corner Desk", "349.00", CatalogFixtures.CORNER_DESKS);
        assertThatThrownBy(() -> new InMemoryCatalogRepository(
                CatalogFixtures.categories(), List.of(first, second)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("REPO-001");
    }

    @Test
    void returnsSnapshotsThatDoNotChangeWithTheInputs() {
        List<Category> categories = new ArrayList<>(CatalogFixtures.categories());
        Product desk = CatalogFixtures.active(
                "REPO-001", "Standing Desk", "299.00", CatalogFixtures.STANDING_DESKS);
        List<Product> products = new ArrayList<>(List.of(desk));
        InMemoryCatalogRepository repository = new InMemoryCatalogRepository(categories, products);

        categories.clear();
        products.clear();

        assertThat(repository.findAllCategories()).hasSize(6);
        assertThat(repository.findAllProducts()).containsExactly(desk);
        List<Product> productSnapshot = repository.findAllProducts();
        List<Category> categorySnapshot = repository.findAllCategories();
        assertThatThrownBy(() -> productSnapshot.add(desk))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> categorySnapshot.clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
