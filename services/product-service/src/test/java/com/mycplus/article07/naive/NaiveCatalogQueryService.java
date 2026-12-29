package com.mycplus.article07.naive;

import com.mycplus.platform.product.application.CatalogRepository;
import com.mycplus.platform.product.application.Page;
import com.mycplus.platform.product.application.ProductQuery;
import com.mycplus.platform.product.domain.CategoryTree;
import com.mycplus.platform.product.domain.Product;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Deliberately incomplete query service for the failure demo: it omits the active-status filter.
 * It lives outside the application package and is never part of the production service.
 */
final class NaiveCatalogQueryService {

    private final CatalogRepository repository;

    NaiveCatalogQueryService(CatalogRepository repository) {
        this.repository = repository;
    }

    Page<Product> search(ProductQuery query) {
        Set<UUID> categoryIds = query.categoryId() == null
                ? null
                : new CategoryTree(repository.findAllCategories()).subtreeIds(query.categoryId());
        String search = query.search();
        List<Product> matched = repository.findAllProducts().stream()
                .filter(product -> categoryIds == null || categoryIds.contains(product.categoryId()))
                .filter(product -> search.isEmpty() || matches(product, search))
                .sorted(query.sort().comparator())
                .toList();
        long offset = (long) query.page() * query.size();
        List<Product> content = offset >= matched.size()
                ? List.of()
                : matched.stream().skip(offset).limit(query.size()).toList();
        return new Page<>(content, query.page(), query.size(), matched.size());
    }

    private static boolean matches(Product product, String search) {
        return product.name().toLowerCase(Locale.ROOT).contains(search)
                || product.sku().value().toLowerCase(Locale.ROOT).contains(search);
    }
}
