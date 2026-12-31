package com.mycplus.platform.product.application;

import com.mycplus.platform.product.domain.CategoryTree;
import com.mycplus.platform.product.domain.Product;
import com.mycplus.platform.product.domain.PublicationStatus;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Public catalog reads over the repository port.
 */
public final class CatalogQueryService {

    private final CatalogRepository repository;

    public CatalogQueryService(CatalogRepository repository) {
        if (repository == null) {
            throw new IllegalArgumentException("repository must not be null");
        }
        this.repository = repository;
    }

    public Optional<ProductWithCategory> findActiveProduct(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("product id must not be null");
        }
        return repository.findProductWithCategoryById(id)
                .filter(product -> product.product().status() == PublicationStatus.ACTIVE);
    }

    public Page<ProductWithCategory> search(ProductQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("query must not be null");
        }
        Set<UUID> categoryIds = query.categoryId() == null
                ? null
                : categoryTree().subtreeIds(query.categoryId());
        return repository.searchActive(query, categoryIds);
    }

    public CategoryTree categoryTree() {
        return new CategoryTree(repository.findAllCategories());
    }

    /**
     * The most expensive active products, best first. This is a code-only report query; the
     * public HTTP read model in Article 05 does not expose it.
     */
    public List<Product> topPriced(int limit) {
        List<Product> active = repository.findAllProducts().stream()
                .filter(product -> product.status() == PublicationStatus.ACTIVE)
                .toList();
        return TopK.best(active, ProductSort.PRICE_DESC.comparator(), limit);
    }

    public Map<UUID, List<Product>> activeProductsByCategory() {
        Map<UUID, List<Product>> grouped = repository.findAllProducts().stream()
                .filter(product -> product.status() == PublicationStatus.ACTIVE)
                .sorted(ProductSort.NAME_ASC.comparator())
                .collect(Collectors.groupingBy(Product::categoryId));
        Map<UUID, List<Product>> result = new LinkedHashMap<>();
        grouped.forEach((categoryId, products) -> result.put(categoryId, List.copyOf(products)));
        return Collections.unmodifiableMap(result);
    }

}
