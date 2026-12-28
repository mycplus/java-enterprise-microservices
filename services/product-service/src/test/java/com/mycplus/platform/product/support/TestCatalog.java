package com.mycplus.platform.product.support;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.domain.Category;
import com.mycplus.platform.product.domain.Product;

import java.util.List;

/**
 * A small catalog for API tests. Active products have distinct names, prices and categories.
 */
public record TestCatalog(
        Product cornerDesk,
        Product standingDesk,
        Product electricDesk,
        Product taskChair,
        Product meshChair,
        Product draftDesk,
        Product archivedChair) {

    public static TestCatalog standard() {
        return new TestCatalog(
                CatalogFixtures.active(
                        "DSK-CORNER-01", "Corner Desk Oak", "429.00", CatalogFixtures.CORNER_DESKS),
                CatalogFixtures.active(
                        "DSK-STAND-01", "Standing Desk Walnut", "649.00", CatalogFixtures.STANDING_DESKS),
                CatalogFixtures.active(
                        "DSK-ELEC-01", "Electric Standing Desk Pro", "899.00",
                        CatalogFixtures.ELECTRIC_STANDING_DESKS),
                CatalogFixtures.active("CHR-TASK-01", "Task Chair", "199.00", CatalogFixtures.CHAIRS),
                CatalogFixtures.active(
                        "CHR-MESH-01", "Ergonomic Mesh Chair", "329.00", CatalogFixtures.CHAIRS),
                CatalogFixtures.draft(
                        "DSK-CORNER-03", "Corner Desk Draft", "399.00", CatalogFixtures.CORNER_DESKS),
                CatalogFixtures.archived(
                        "CHR-EXEC-01", "Executive Chair Archive", "799.00", CatalogFixtures.CHAIRS));
    }

    public List<Category> categories() {
        return CatalogFixtures.categories();
    }

    public List<Product> products() {
        return List.of(
                cornerDesk, standingDesk, electricDesk, taskChair, meshChair, draftDesk, archivedChair);
    }
}
