-- User Service owns these tables. The Keycloak subject is the only identity link; credentials,
-- roles and sessions stay in Keycloak. No cross-schema foreign key exists.

CREATE TABLE customer_profile (
    id UUID NOT NULL,
    keycloak_subject VARCHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    email VARCHAR(254) NOT NULL,
    default_address_id UUID NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_customer_profile_subject UNIQUE (keycloak_subject),
    CONSTRAINT ck_customer_profile_subject_not_blank CHECK (TRIM(keycloak_subject) <> ''),
    CONSTRAINT ck_customer_profile_email_not_blank CHECK (TRIM(email) <> '')
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_uca1400_as_ci;

CREATE TABLE customer_address (
    id UUID NOT NULL,
    customer_profile_id UUID NOT NULL,
    recipient VARCHAR(120) NOT NULL,
    address_line VARCHAR(200) NOT NULL,
    city VARCHAR(100) NOT NULL,
    region VARCHAR(100) NULL,
    postal_code VARCHAR(20) NULL,
    country CHAR(2) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_customer_address_profile FOREIGN KEY (customer_profile_id)
        REFERENCES customer_profile (id) ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT ck_customer_address_recipient_not_blank CHECK (TRIM(recipient) <> ''),
    CONSTRAINT ck_customer_address_line_not_blank CHECK (TRIM(address_line) <> ''),
    CONSTRAINT ck_customer_address_city_not_blank CHECK (TRIM(city) <> ''),
    CONSTRAINT ck_customer_address_country CHECK (country REGEXP '^[A-Z]{2}\\z'),
    CONSTRAINT ck_customer_address_region CHECK (region IS NULL OR TRIM(region) <> ''),
    CONSTRAINT ck_customer_address_postal CHECK (postal_code IS NULL OR TRIM(postal_code) <> ''),
    KEY ix_customer_address_profile (customer_profile_id)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_uca1400_as_ci;

-- The foreign key proves the address exists. The service transaction proves it belongs to the
-- same profile before it changes this pointer.
ALTER TABLE customer_profile
    ADD CONSTRAINT fk_customer_profile_default_address FOREIGN KEY (default_address_id)
        REFERENCES customer_address (id) ON DELETE SET NULL ON UPDATE RESTRICT;
