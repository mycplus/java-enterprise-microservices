package com.mycplus.platform.product.application;

import com.mycplus.platform.product.domain.Category;
import com.mycplus.platform.product.domain.Product;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.function.BiFunction;

/**
 * Admin catalog use cases over the repository port.
 *
 * <p>Category existence is a catalog rule checked here. The domain still owns the product's
 * value rules and publication state machine. The service translates repository and domain
 * failures into application exceptions so callers do not depend on their internal exception
 * types.
 */
public class CatalogAdminService {

    private final CatalogRepository repository;
    private final Clock clock;

    public CatalogAdminService(CatalogRepository repository, Clock clock) {
        if (repository == null) {
            throw new IllegalArgumentException("repository must not be null");
        }
        if (clock == null) {
            throw new IllegalArgumentException("clock must not be null");
        }
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ProductWithCategory get(UUID id) {
        return requireProduct(id);
    }

    @Transactional
    public ProductWithCategory create(ProductDetails details) {
        if (details == null) {
            throw new IllegalArgumentException("details must not be null");
        }
        Category category = requireCategory(details.categoryId());
        Instant now = clock.instant();
        Product product;
        try {
            product = Product.create(
                    details.sku(), details.name(), details.price(), details.categoryId(), now);
        } catch (IllegalArgumentException ex) {
            throw new InvalidProductException(ex.getMessage(), ex);
        }
        save(product);
        return new ProductWithCategory(product, category.name());
    }

    @Transactional
    public ProductWithCategory update(UUID id, ProductDetails details) {
        if (details == null) {
            throw new IllegalArgumentException("details must not be null");
        }
        ProductWithCategory current = requireProduct(id);
        Product existing = current.product();
        Instant now = clock.instant();
        Product updated;
        try {
            updated = existing.withDetails(
                    details.sku(), details.name(), details.price(), details.categoryId(), now);
        } catch (IllegalStateException ex) {
            throw new ProductStateException(ex.getMessage(), ex);
        } catch (IllegalArgumentException ex) {
            throw new InvalidProductException(ex.getMessage(), ex);
        }
        Category category = requireCategory(details.categoryId());
        save(updated);
        return new ProductWithCategory(updated, category.name());
    }

    @Transactional
    public ProductWithCategory publish(UUID id) {
        return transition(id, (product, now) -> product.publish(now));
    }

    @Transactional
    public ProductWithCategory unpublish(UUID id) {
        return transition(id, (product, now) -> product.unpublish(now));
    }

    @Transactional
    public ProductWithCategory archive(UUID id) {
        return transition(id, (product, now) -> product.archive(now));
    }

    private ProductWithCategory transition(UUID id, BiFunction<Product, Instant, Product> action) {
        ProductWithCategory current = requireProduct(id);
        Instant now = clock.instant();
        Product changed;
        try {
            changed = action.apply(current.product(), now);
        } catch (IllegalStateException ex) {
            throw new ProductStateException(ex.getMessage(), ex);
        }
        save(changed);
        return new ProductWithCategory(changed, current.categoryName());
    }

    private ProductWithCategory requireProduct(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("product id must not be null");
        }
        return repository.findProductWithCategoryById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    private Category requireCategory(UUID categoryId) {
        if (categoryId == null) {
            throw new IllegalArgumentException("category id must not be null");
        }
        return repository.findCategoryById(categoryId)
                .orElseThrow(() -> new CategoryNotFoundException(categoryId));
    }

    private void save(Product product) {
        try {
            repository.saveProduct(product);
        } catch (IllegalStateException ex) {
            throw new SkuConflictException("SKU is already used by another product", ex);
        }
    }
}
