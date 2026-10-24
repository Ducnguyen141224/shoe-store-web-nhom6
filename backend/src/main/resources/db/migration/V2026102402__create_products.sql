CREATE TABLE products (
    id BIGINT NOT NULL AUTO_INCREMENT,
    version BIGINT NOT NULL DEFAULT 0,
    category_id BIGINT NOT NULL,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(200) NOT NULL,
    slug VARCHAR(180) NOT NULL,
    description VARCHAR(10000),
    material VARCHAR(1000),
    gender VARCHAR(16),
    price DECIMAL(15,2),
    compare_at_price DECIMAL(15,2),
    lifecycle_status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    published_at DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_products_code UNIQUE (code),
    CONSTRAINT uk_products_slug UNIQUE (slug),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id)
        REFERENCES categories(id) ON DELETE RESTRICT,
    CONSTRAINT ck_products_gender CHECK (gender IS NULL OR gender IN ('MALE', 'FEMALE', 'UNISEX')),
    CONSTRAINT ck_products_lifecycle CHECK (lifecycle_status IN ('DRAFT', 'ACTIVE', 'INACTIVE')),
    CONSTRAINT ck_products_price CHECK (price IS NULL OR price >= 0),
    CONSTRAINT ck_products_compare_price CHECK
        (compare_at_price IS NULL OR (price IS NOT NULL AND compare_at_price >= price)),
    INDEX ix_products_listing (lifecycle_status, category_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
