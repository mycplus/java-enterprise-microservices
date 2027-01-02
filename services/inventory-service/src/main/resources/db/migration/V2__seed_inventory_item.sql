-- The desk from the catalog series, product id 00000000-0000-0000-0000-000000000001, gets stock
-- so the local example works before an administrator adds anything. Five units is exactly the
-- default low-stock threshold, so the seeded item shows up in that list too.

INSERT INTO inventory_item (product_id, on_hand, reserved, version)
VALUES ('00000000-0000-0000-0000-000000000001', 5, 0, 0);

INSERT INTO stock_movement (id, product_id, delta, on_hand_after, reason, occurred_at)
VALUES ('00000000-0000-0000-0000-000000000101',
        '00000000-0000-0000-0000-000000000001',
        5, 5, 'Initial stock', CURRENT_TIMESTAMP(6));
