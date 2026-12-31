package com.mycplus.platform.product.application;

import com.mycplus.platform.product.domain.Category;
import com.mycplus.platform.product.domain.Product;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Persistence boundary for the product catalog.
 *
 * <p>{@link #saveProduct(Product)} inserts or replaces a product by id. An implementation
 * rejects a SKU that belongs to a different product id. Category existence and the acyclic
 * category tree are catalog rules checked by implementations and use cases, not by the
 * product or category records alone. A duplicate SKU is reported as
 * {@link SkuConflictException}; a stale write is reported as
 * {@link ProductVersionConflictException}.
 */
public interface CatalogRepository {

    Optional<Product> findProductById(UUID id);

    List<Product> findAllProducts();

    void saveProduct(Product product);

    Optional<Category> findCategoryById(UUID id);

    List<Category> findAllCategories();

    /**
     * Reads a product with the name of its category, in any publication status.
     */
    Optional<ProductWithCategory> findProductWithCategoryById(UUID id);

    /**
     * Returns one page of active products, ordered and filtered in the adapter.
     *
     * @param query the search text, sort and page
     * @param categoryIds the allowed category subtree; null means no category filter. An empty
     *                    set means no product can match.
     */
    Page<ProductWithCategory> searchActive(ProductQuery query, Set<UUID> categoryIds);
}
