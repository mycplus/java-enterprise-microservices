package com.mycplus.platform.product.infrastructure;

import com.mycplus.platform.product.domain.Money;
import com.mycplus.platform.product.domain.Product;
import com.mycplus.platform.product.domain.Sku;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Sample products for the local profile.
 *
 * <p>The six categories come from the V2 migration. These products are saved once, when the
 * product table is empty, by the local seeder. Product ids are generated at that point; take an
 * id from a list or create response.
 */
public final class SampleCatalog {

    private static final UUID DESKS = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SEATING = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID CORNER_DESKS = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID STANDING_DESKS = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final UUID ELECTRIC_STANDING_DESKS =
            UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final UUID CHAIRS = UUID.fromString("00000000-0000-0000-0000-000000000006");

    private SampleCatalog() {
    }

    public static List<Product> products(Instant now) {
        return List.of(
                active("CHR-MESH-01", "Ergonomic Mesh Chair", "329.00", CHAIRS, now),
                active("CHR-TASK-01", "Task Chair", "199.00", CHAIRS, now),
                active("CHR-STOOL-01", "Adjustable Stool", "149.00", CHAIRS, now),
                active("DSK-CORNER-01", "Corner Desk Oak", "429.00", CORNER_DESKS, now),
                active("DSK-CORNER-02", "Corner Desk Walnut", "479.00", CORNER_DESKS, now),
                active("DSK-STAND-01", "Standing Desk Walnut", "649.00", STANDING_DESKS, now),
                active("DSK-ELEC-01", "Electric Standing Desk Pro", "899.00", ELECTRIC_STANDING_DESKS, now),
                active("DSK-ELEC-02", "Electric Standing Desk Lite", "749.00", ELECTRIC_STANDING_DESKS, now),
                active("DSK-WRITE-01", "Writing Desk", "279.00", DESKS, now),
                draft("DSK-CORNER-03", "Corner Desk Draft", "399.00", CORNER_DESKS, now),
                draft("CHR-LOUNGE-01", "Lounge Chair Draft", "559.00", CHAIRS, now),
                archived("CHR-EXEC-01", "Executive Chair Archive", "799.00", CHAIRS, now));
    }

    private static Product active(
            String sku, String name, String price, UUID categoryId, Instant now) {
        return draft(sku, name, price, categoryId, now).publish(now);
    }

    private static Product draft(
            String sku, String name, String price, UUID categoryId, Instant now) {
        return Product.create(new Sku(sku), name, Money.usd(price), categoryId, now);
    }

    private static Product archived(
            String sku, String name, String price, UUID categoryId, Instant now) {
        return draft(sku, name, price, categoryId, now).publish(now).archive(now);
    }
}
