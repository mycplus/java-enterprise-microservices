-- Inventory Service owns these tables. product_id and order_id are opaque references: no Product
-- or Order foreign key exists. Reserved units belong to HELD reservations; on_hand >= reserved >= 0.

CREATE TABLE inventory_item (
    product_id UUID NOT NULL,
    on_hand INT NOT NULL,
    reserved INT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_inventory_item PRIMARY KEY (product_id),
    CONSTRAINT ck_inventory_item_counts CHECK (on_hand >= reserved AND reserved >= 0)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_uca1400_as_ci;

CREATE TABLE stock_reservation (
    id UUID NOT NULL,
    order_id UUID NOT NULL,
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_stock_reservation PRIMARY KEY (id),
    CONSTRAINT uq_stock_reservation_order UNIQUE (order_id),
    CONSTRAINT ck_stock_reservation_status CHECK (status IN ('HELD', 'RELEASED')),
    KEY ix_stock_reservation_expiry (status, expires_at)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_uca1400_as_ci;

CREATE TABLE stock_reservation_line (
    reservation_id UUID NOT NULL,
    product_id UUID NOT NULL,
    quantity INT NOT NULL,
    CONSTRAINT pk_stock_reservation_line PRIMARY KEY (reservation_id, product_id),
    CONSTRAINT fk_stock_reservation_line_reservation FOREIGN KEY (reservation_id)
        REFERENCES stock_reservation (id) ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT ck_stock_reservation_line_quantity CHECK (quantity > 0)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_uca1400_as_ci;

-- BR-15: every change to on_hand is recorded with its reason. The movement is an audit row, not a
-- child of the current stock row, so product_id carries no foreign key.
CREATE TABLE stock_movement (
    id UUID NOT NULL,
    product_id UUID NOT NULL,
    delta INT NOT NULL,
    on_hand_after INT NOT NULL,
    reason VARCHAR(255) NOT NULL,
    occurred_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_stock_movement PRIMARY KEY (id),
    CONSTRAINT ck_stock_movement_after CHECK (on_hand_after >= 0),
    CONSTRAINT ck_stock_movement_reason CHECK (TRIM(reason) <> ''),
    KEY ix_stock_movement_product_time (product_id, occurred_at)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_uca1400_as_ci;
