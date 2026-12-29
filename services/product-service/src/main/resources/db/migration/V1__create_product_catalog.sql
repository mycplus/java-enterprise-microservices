-- Product Service owns these tables. Other services keep UUID references or snapshots,
-- never foreign keys that cross a schema boundary.

CREATE TABLE category (
    id UUID NOT NULL,
    name VARCHAR(80) NOT NULL,
    parent_id UUID NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_category_parent FOREIGN KEY (parent_id)
        REFERENCES category (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_category_parent_not_self
        CHECK (parent_id IS NULL OR parent_id <> id),
    CONSTRAINT ck_category_name_not_blank CHECK (TRIM(name) <> ''),
    KEY ix_category_parent (parent_id)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_uca1400_as_ci;

CREATE TABLE product (
    id UUID NOT NULL,
    sku VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    name VARCHAR(120) NOT NULL,
    price DECIMAL(19,2) NOT NULL,
    currency CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    category_id UUID NOT NULL,
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_product_sku UNIQUE (sku),
    CONSTRAINT fk_product_category FOREIGN KEY (category_id)
        REFERENCES category (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    -- \z is the very end of the text. A $ would also accept a line break after the SKU.
    CONSTRAINT ck_product_sku_format CHECK (
        CHAR_LENGTH(sku) BETWEEN 3 AND 24
        AND sku REGEXP '^[A-Z0-9]+(-[A-Z0-9]+)*\\z'
    ),
    CONSTRAINT ck_product_price_positive CHECK (price > 0),
    CONSTRAINT ck_product_currency_usd CHECK (currency = 'USD'),
    CONSTRAINT ck_product_status
        CHECK (status IN ('DRAFT', 'ACTIVE', 'ARCHIVED')),
    CONSTRAINT ck_product_name_not_blank CHECK (TRIM(name) <> ''),
    KEY ix_product_category (category_id),
    KEY ix_product_status_name (status, name, id),
    KEY ix_product_status_price (status, price, id)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_uca1400_as_ci;
