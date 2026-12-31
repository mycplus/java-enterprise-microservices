package com.mycplus.platform.product.web;

import com.mycplus.platform.product.application.InvalidProductException;
import com.mycplus.platform.product.application.Page;
import com.mycplus.platform.product.application.ProductDetails;
import com.mycplus.platform.product.application.ProductWithCategory;
import com.mycplus.platform.product.domain.Category;
import com.mycplus.platform.product.domain.CategoryTree;
import com.mycplus.platform.product.domain.Money;
import com.mycplus.platform.product.domain.Sku;

import java.util.List;

/**
 * Maps between HTTP records and the application and domain types.
 */
final class CatalogWebMapper {

    private CatalogWebMapper() {
    }

    static ProductDetails toDetails(ProductRequest request) {
        try {
            return new ProductDetails(
                    new Sku(request.sku()),
                    request.name(),
                    Money.usd(request.price()),
                    request.categoryId());
        } catch (IllegalArgumentException ex) {
            throw new InvalidProductException(ex.getMessage(), ex);
        }
    }

    static ProductResponse toResponse(ProductWithCategory view) {
        return new ProductResponse(
                view.product().id(),
                view.product().sku().value(),
                view.product().name(),
                view.product().price().amount().toPlainString(),
                view.product().categoryId(),
                view.categoryName(),
                view.product().status().name());
    }

    static ProductPageResponse toPage(Page<ProductWithCategory> page) {
        return new ProductPageResponse(
                page.content().stream().map(CatalogWebMapper::toResponse).toList(),
                page.page(),
                page.size(),
                page.totalElements(),
                page.totalPages());
    }

    static List<CategoryNodeResponse> toCategoryTree(CategoryTree tree) {
        return tree.roots().stream().map(root -> toCategoryNode(tree, root)).toList();
    }

    private static CategoryNodeResponse toCategoryNode(CategoryTree tree, Category category) {
        List<CategoryNodeResponse> children = tree.childrenOf(category.id()).stream()
                .map(child -> toCategoryNode(tree, child))
                .toList();
        return new CategoryNodeResponse(category.id(), category.name(), children);
    }
}
