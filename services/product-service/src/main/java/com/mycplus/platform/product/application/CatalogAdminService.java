package com.mycplus.platform.product.application;

import com.mycplus.platform.product.domain.Product;

import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Admin catalog use cases over the repository port.
 *
 * <p>Category existence is a catalog rule checked here. The domain still owns the product's
 * value rules and publication state machine. The service translates repository and domain
 * failures into application exceptions so callers do not depend on their internal exception
 * types.
 */
public final class CatalogAdminService {

    private final CatalogRepository repository;

    public CatalogAdminService(CatalogRepository repository) {
        if (repository == null) {
            throw new IllegalArgumentException("repository must not be null");
        }
        this.repository = repository;
    }

    public Product get(UUID id) {
        return requireProduct(id);
    }

    public Product create(ProductDetails details) {
        if (details == null) {
            throw new IllegalArgumentException("details must not be null");
        }
        requireCategory(details.categoryId());
        Product product;
        try {
            product = Product.create(details.sku(), details.name(), details.price(), details.categoryId());
        } catch (IllegalArgumentException ex) {
            throw new InvalidProductException(ex.getMessage(), ex);
        }
        save(product);
        return product;
    }

    public Product update(UUID id, ProductDetails details) {
        if (details == null) {
            throw new IllegalArgumentException("details must not be null");
        }
        Product existing = requireProduct(id);
        Product updated;
        try {
            updated = existing.withDetails(
                    details.sku(), details.name(), details.price(), details.categoryId());
        } catch (IllegalStateException ex) {
            throw new ProductStateException(ex.getMessage(), ex);
        } catch (IllegalArgumentException ex) {
            throw new InvalidProductException(ex.getMessage(), ex);
        }
        requireCategory(details.categoryId());
        save(updated);
        return updated;
    }

    public Product publish(UUID id) {
        return transition(id, Product::publish);
    }

    public Product unpublish(UUID id) {
        return transition(id, Product::unpublish);
    }

    public Product archive(UUID id) {
        return transition(id, Product::archive);
    }

    private Product transition(UUID id, UnaryOperator<Product> action) {
        Product existing = requireProduct(id);
        Product changed;
        try {
            changed = action.apply(existing);
        } catch (IllegalStateException ex) {
            throw new ProductStateException(ex.getMessage(), ex);
        }
        save(changed);
        return changed;
    }

    private Product requireProduct(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("product id must not be null");
        }
        return repository.findProductById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }

    private void requireCategory(UUID categoryId) {
        if (categoryId == null) {
            throw new IllegalArgumentException("category id must not be null");
        }
        if (repository.findCategoryById(categoryId).isEmpty()) {
            throw new CategoryNotFoundException(categoryId);
        }
    }

    private void save(Product product) {
        try {
            repository.saveProduct(product);
        } catch (IllegalStateException ex) {
            throw new SkuConflictException("SKU is already used by another product", ex);
        }
    }
}
