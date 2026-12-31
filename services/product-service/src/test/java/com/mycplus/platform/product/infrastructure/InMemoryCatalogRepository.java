package com.mycplus.platform.product.infrastructure;

import com.mycplus.platform.product.application.CatalogRepository;
import com.mycplus.platform.product.application.Page;
import com.mycplus.platform.product.application.ProductQuery;
import com.mycplus.platform.product.application.ProductWithCategory;
import com.mycplus.platform.product.domain.Category;
import com.mycplus.platform.product.domain.CategoryTree;
import com.mycplus.platform.product.domain.Product;
import com.mycplus.platform.product.domain.PublicationStatus;
import com.mycplus.platform.product.domain.Sku;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A single-process catalog held in collections.
 *
 * <p>Categories are seed data; no operation adds or removes them. Products are indexed by id and
 * by SKU. The SKU index stores the owning product id, so a product can replace itself and still
 * release its old SKU. Product iteration order is unspecified.
 *
 * <p>A web server calls this class from many threads, so the methods that touch the product maps
 * take turns. Reading a product and saving a changed copy are still two calls, and another request
 * can save in between.
 */
public final class InMemoryCatalogRepository implements CatalogRepository {

    private final CategoryTree categoryTree;
    private final Map<UUID, Product> productsById = new HashMap<>();
    private final Map<Sku, UUID> productIdBySku = new HashMap<>();

    public InMemoryCatalogRepository(Collection<Category> categories, Collection<Product> products) {
        if (categories == null) {
            throw new IllegalArgumentException("categories must not be null");
        }
        if (products == null) {
            throw new IllegalArgumentException("products must not be null");
        }
        this.categoryTree = new CategoryTree(categories);
        for (Product product : products) {
            saveProduct(product);
        }
    }

    @Override
    public synchronized Optional<Product> findProductById(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("product id must not be null");
        }
        return Optional.ofNullable(productsById.get(id));
    }

    @Override
    public synchronized List<Product> findAllProducts() {
        return List.copyOf(productsById.values());
    }

    @Override
    public synchronized void saveProduct(Product product) {
        if (product == null) {
            throw new IllegalArgumentException("product must not be null");
        }
        if (categoryTree.findById(product.categoryId()).isEmpty()) {
            throw new IllegalArgumentException("category " + product.categoryId() + " does not exist");
        }
        UUID skuOwner = productIdBySku.get(product.sku());
        if (skuOwner != null && !skuOwner.equals(product.id())) {
            throw new IllegalStateException(
                    "SKU " + product.sku() + " is already used by product " + skuOwner);
        }

        Product previous = productsById.put(product.id(), product);
        if (previous != null && !previous.sku().equals(product.sku())) {
            productIdBySku.remove(previous.sku());
        }
        productIdBySku.put(product.sku(), product.id());
    }

    @Override
    public Optional<Category> findCategoryById(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("category id must not be null");
        }
        return categoryTree.findById(id);
    }

    @Override
    public List<Category> findAllCategories() {
        return categoryTree.depthFirst();
    }

    @Override
    public synchronized Optional<ProductWithCategory> findProductWithCategoryById(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("product id must not be null");
        }
        Product product = productsById.get(id);
        return product == null ? Optional.empty() : Optional.of(toView(product));
    }

    @Override
    public synchronized Page<ProductWithCategory> searchActive(ProductQuery query, Set<UUID> categoryIds) {
        if (query == null) {
            throw new IllegalArgumentException("query must not be null");
        }
        if (categoryIds != null && categoryIds.isEmpty()) {
            return new Page<>(List.of(), query.page(), query.size(), 0);
        }
        String search = query.search();
        List<Product> matched = productsById.values().stream()
                .filter(product -> product.status() == PublicationStatus.ACTIVE)
                .filter(product -> categoryIds == null || categoryIds.contains(product.categoryId()))
                .filter(product -> search.isEmpty() || matches(product, search))
                .sorted(query.sort().comparator())
                .toList();
        long offset = (long) query.page() * query.size();
        List<ProductWithCategory> content = offset >= matched.size()
                ? List.of()
                : matched.stream().skip(offset).limit(query.size()).map(this::toView).toList();
        return new Page<>(content, query.page(), query.size(), matched.size());
    }

    private ProductWithCategory toView(Product product) {
        Category category = categoryTree.findById(product.categoryId())
                .orElseThrow(() -> new IllegalStateException(
                        "category " + product.categoryId() + " does not exist"));
        return new ProductWithCategory(product, category.name());
    }

    private static boolean matches(Product product, String search) {
        return product.name().toLowerCase(Locale.ROOT).contains(search)
                || product.sku().value().toLowerCase(Locale.ROOT).contains(search);
    }
}
