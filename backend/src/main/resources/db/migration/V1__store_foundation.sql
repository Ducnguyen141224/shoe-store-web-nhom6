CREATE TABLE users (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    full_name NVARCHAR(120) NOT NULL,
    normalized_email VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL,
    active BIT NOT NULL,
    version BIGINT NOT NULL
);
CREATE TABLE products (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    slug VARCHAR(160) NOT NULL UNIQUE,
    name NVARCHAR(160) NOT NULL,
    price DECIMAL(19,0) NOT NULL,
    image_url VARCHAR(1000),
    active BIT NOT NULL,
    version BIGINT NOT NULL
);
CREATE TABLE product_variants (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products(id),
    sku VARCHAR(80) NOT NULL UNIQUE,
    color NVARCHAR(80) NOT NULL,
    size_label VARCHAR(20) NOT NULL,
    stock_quantity INT NOT NULL,
    active BIT NOT NULL,
    version BIGINT NOT NULL,
    UNIQUE(product_id, color, size_label)
);
CREATE TABLE coupons (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE,
    discount_type VARCHAR(20) NOT NULL,
    discount_value DECIMAL(19,0) NOT NULL,
    maximum_discount DECIMAL(19,0),
    minimum_subtotal DECIMAL(19,0) NOT NULL,
    starts_at DATETIME2 NOT NULL,
    expires_at DATETIME2 NOT NULL,
    usage_limit INT NOT NULL,
    per_user_limit INT NOT NULL,
    used_count INT NOT NULL,
    active BIT NOT NULL,
    version BIGINT NOT NULL
);
CREATE TABLE orders (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    order_code VARCHAR(50) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL REFERENCES users(id),
    idempotency_key VARCHAR(80) NOT NULL,
    request_fingerprint VARCHAR(64) NOT NULL,
    cart_fingerprint VARCHAR(64) NOT NULL,
    recipient NVARCHAR(120) NOT NULL,
    phone VARCHAR(25) NOT NULL,
    address NVARCHAR(500) NOT NULL,
    status VARCHAR(30) NOT NULL,
    payment_method VARCHAR(20) NOT NULL,
    payment_status VARCHAR(20) NOT NULL,
    subtotal DECIMAL(19,0) NOT NULL,
    discount_amount DECIMAL(19,0) NOT NULL,
    shipping_fee DECIMAL(19,0) NOT NULL,
    total_amount DECIMAL(19,0) NOT NULL,
    coupon_code VARCHAR(40),
    ordered_at DATETIME2 NOT NULL,
    version BIGINT NOT NULL,
    UNIQUE(user_id, idempotency_key)
);
CREATE TABLE order_items (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    order_id BIGINT NOT NULL REFERENCES orders(id),
    variant_id BIGINT NOT NULL REFERENCES product_variants(id),
    sku VARCHAR(80) NOT NULL,
    product_name NVARCHAR(160) NOT NULL,
    color NVARCHAR(80) NOT NULL,
    size_label VARCHAR(20) NOT NULL,
    image_url VARCHAR(1000),
    quantity INT NOT NULL,
    unit_price DECIMAL(19,0) NOT NULL,
    line_total DECIMAL(19,0) NOT NULL
);
CREATE TABLE coupon_redemptions (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    coupon_id BIGINT NOT NULL REFERENCES coupons(id),
    user_id BIGINT NOT NULL REFERENCES users(id),
    order_id BIGINT NOT NULL UNIQUE REFERENCES orders(id)
);
CREATE INDEX ix_redemption_coupon_user ON coupon_redemptions(coupon_id, user_id);
CREATE TABLE wishlist_items (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    product_id BIGINT NOT NULL REFERENCES products(id),
    UNIQUE(user_id, product_id)
);
CREATE TABLE newsletter_subscriptions (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    normalized_email VARCHAR(254) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL,
    confirmation_hash VARCHAR(64),
    unsubscribe_hash VARCHAR(64),
    confirmation_expires_at DATETIME2,
    consent_at DATETIME2 NOT NULL
);
CREATE TABLE contact_messages (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    full_name NVARCHAR(120) NOT NULL,
    email VARCHAR(254) NOT NULL,
    subject NVARCHAR(160) NOT NULL,
    message NVARCHAR(4000) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at DATETIME2 NOT NULL
);
CREATE TABLE email_outbox (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    recipient VARCHAR(254) NOT NULL,
    subject NVARCHAR(160) NOT NULL,
    body NVARCHAR(4000) NOT NULL,
    status VARCHAR(20) NOT NULL,
    attempts INT NOT NULL,
    next_attempt_at DATETIME2 NOT NULL
);
CREATE INDEX ix_outbox_pending ON email_outbox(status, next_attempt_at);
