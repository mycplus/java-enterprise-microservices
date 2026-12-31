package com.mycplus.platform.product.infrastructure.persistence;

import com.mycplus.platform.product.application.CatalogRepository;
import com.mycplus.platform.product.application.Page;
import com.mycplus.platform.product.application.ProductQuery;
import com.mycplus.platform.product.application.ProductSort;
import com.mycplus.platform.product.application.ProductWithCategory;
import com.mycplus.platform.product.application.ProductVersionConflictException;
import com.mycplus.platform.product.application.SkuConflictException;
import com.mycplus.platform.product.domain.Category;
import com.mycplus.platform.product.domain.Money;
import com.mycplus.platform.product.domain.Product;
import com.mycplus.platform.product.domain.PublicationStatus;
import com.mycplus.platform.product.domain.Sku;
import jakarta.persistence.OptimisticLockException;
import org.hibernate.StaleObjectStateException;
import org.springframework.context.annotation.Profile;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.Currency;
import java.sql.SQLException;

/**
 * JPA adapter for the catalog port.
 *
 * <p>Entities stay inside this package. The adapter maps rows to the domain records and to the
 * application read model; the HTTP layer never sees an entity or a Hibernate proxy.
 */
@Repository
@Profile("!test")
@Transactional(readOnly = true)
public class JpaCatalogRepository implements CatalogRepository {

    private final ProductJpaRepository products;
    private final CategoryJpaRepository categories;

    public JpaCatalogRepository(ProductJpaRepository products, CategoryJpaRepository categories) {
        this.products = products;
        this.categories = categories;
    }

    @Override
    public Optional<Product> findProductById(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("product id must not be null");
        }
        return products.findWithCategoryById(id).map(this::toProduct);
    }

    @Override
    public List<Product> findAllProducts() {
        return products.findAllWithCategory().stream().map(this::toProduct).toList();
    }

    @Override
    @Transactional
    public void saveProduct(Product product) {
        if (product == null) {
            throw new IllegalArgumentException("product must not be null");
        }
        ProductEntity entity = products.findById(product.id()).orElse(null);
        if (entity == null) {
            entity = new ProductEntity();
            entity.setId(product.id());
            entity.setCreatedAt(product.createdAt());
        }
        entity.setSku(product.sku().value());
        entity.setName(product.name());
        entity.setPrice(product.price().amount());
        entity.setCurrency(product.price().currency().getCurrencyCode());
        entity.setCategory(categories.getReferenceById(product.categoryId()));
        entity.setStatus(product.status().name());
        entity.setUpdatedAt(product.updatedAt());
        try {
            products.saveAndFlush(entity);
        } catch (RuntimeException ex) {
            if (isDuplicateSku(ex)) {
                throw new SkuConflictException("SKU is already used by another product", ex);
            }
            if (isVersionConflict(ex)) {
                throw new ProductVersionConflictException(
                        "The product changed since it was loaded. Read it again and retry.", ex);
            }
            throw ex;
        }
    }

    @Override
    public Optional<Category> findCategoryById(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("category id must not be null");
        }
        return categories.findById(id).map(JpaCatalogRepository::toCategory);
    }

    @Override
    public List<Category> findAllCategories() {
        return categories.findAll().stream().map(JpaCatalogRepository::toCategory).toList();
    }

    @Override
    public Optional<ProductWithCategory> findProductWithCategoryById(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("product id must not be null");
        }
        return products.findWithCategoryById(id).map(this::toView);
    }

    @Override
    public Page<ProductWithCategory> searchActive(ProductQuery query, Set<UUID> categoryIds) {
        if (query == null) {
            throw new IllegalArgumentException("query must not be null");
        }
        if (categoryIds != null && categoryIds.isEmpty()) {
            return new Page<>(List.of(), query.page(), query.size(), 0);
        }
        Pageable pageable = PageRequest.of(query.page(), query.size(), sort(query.sort()));
        if (pageable.getOffset() > Integer.MAX_VALUE) {
            // Hibernate takes the offset as an int. No catalog reaches that far, so the page is empty.
            long total = findActive(query.search(), categoryIds, PageRequest.of(0, 1)).getTotalElements();
            return new Page<>(List.of(), query.page(), query.size(), total);
        }
        var result = findActive(query.search(), categoryIds, pageable);
        return new Page<>(
                result.getContent().stream().map(this::toView).toList(),
                query.page(),
                query.size(),
                result.getTotalElements());
    }

    private org.springframework.data.domain.Page<ProductEntity> findActive(
            String search, Set<UUID> categoryIds, Pageable pageable) {
        boolean asciiSearch = isAscii(search);
        if (categoryIds == null) {
            return asciiSearch
                    ? products.searchActive(search, pageable)
                    : products.searchActiveByName(search, pageable);
        }
        return asciiSearch
                ? products.searchActiveInCategories(search, categoryIds, pageable)
                : products.searchActiveInCategoriesByName(search, categoryIds, pageable);
    }

    private ProductWithCategory toView(ProductEntity entity) {
        return new ProductWithCategory(toProduct(entity), entity.getCategory().getName());
    }

    private Product toProduct(ProductEntity entity) {
        return Product.reconstitute(
                entity.getId(),
                new Sku(entity.getSku()),
                entity.getName(),
                new Money(entity.getPrice(), Currency.getInstance(entity.getCurrency())),
                entity.getCategory().getId(),
                PublicationStatus.valueOf(entity.getStatus()),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    private static Category toCategory(CategoryEntity entity) {
        return new Category(entity.getId(), entity.getName(), entity.getParentId());
    }

    private static Sort sort(ProductSort sort) {
        return switch (sort) {
            case NAME_ASC -> Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));
            case NAME_DESC -> Sort.by(Sort.Order.desc("name"), Sort.Order.asc("id"));
            case PRICE_ASC -> Sort.by(Sort.Order.asc("price"), Sort.Order.asc("id"));
            case PRICE_DESC -> Sort.by(Sort.Order.desc("price"), Sort.Order.asc("id"));
        };
    }

    private static boolean isDuplicateSku(RuntimeException exception) {
        if (!(exception instanceof DataIntegrityViolationException)) {
            return false;
        }
        String message = NestedExceptionUtils.getMostSpecificCause(exception).getMessage();
        return message != null && message.contains("uq_product_sku");
    }

    private static boolean isVersionConflict(RuntimeException exception) {
        for (Throwable current = exception; current != null; current = current.getCause()) {
            if (current instanceof OptimisticLockingFailureException
                    || current instanceof OptimisticLockException
                    || current instanceof StaleObjectStateException) {
                return true;
            }
            if (current instanceof SQLException sql && sql.getErrorCode() == 1020) {
                return true;
            }
            String message = current.getMessage();
            if (message != null && message.contains("Record has changed since last read")) {
                return true;
            }
        }
        return false;
    }

    private static boolean isAscii(String value) {
        return value.chars().allMatch(character -> character < 128);
    }
}
