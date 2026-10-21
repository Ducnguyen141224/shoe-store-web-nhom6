-- =========================================================================
-- SOLEVA E-Commerce Database Schema Migration (MariaDB / MySQL 8+)
-- Official ERD Implementation (27 tables)
-- =========================================================================

-- 1. Roles
CREATE TABLE IF NOT EXISTS roles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(40) NOT NULL,
    name VARCHAR(100) NOT NULL,
    CONSTRAINT uk_roles_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Categories
CREATE TABLE IF NOT EXISTS categories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(40) NOT NULL,
    slug VARCHAR(140) NOT NULL,
    name VARCHAR(140) NOT NULL,
    description VARCHAR(500) DEFAULT NULL,
    active BIT NOT NULL DEFAULT b'1',
    display_order INT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_categories_code UNIQUE (code),
    CONSTRAINT uk_categories_slug UNIQUE (slug),
    INDEX idx_categories_active (active),
    INDEX idx_categories_display_order (display_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Colors
CREATE TABLE IF NOT EXISTS colors (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(40) NOT NULL,
    name VARCHAR(80) NOT NULL,
    hex_value CHAR(7) NOT NULL,
    active BIT NOT NULL DEFAULT b'1',
    CONSTRAINT uk_colors_code UNIQUE (code),
    INDEX idx_colors_active (active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Sizes
CREATE TABLE IF NOT EXISTS sizes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(40) NOT NULL,
    label VARCHAR(20) NOT NULL,
    size_system VARCHAR(20) NOT NULL,
    sort_order DECIMAL(5,1) NOT NULL DEFAULT 0.0,
    active BIT NOT NULL DEFAULT b'1',
    CONSTRAINT uk_sizes_code UNIQUE (code),
    INDEX idx_sizes_sort_order (sort_order),
    INDEX idx_sizes_active (active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Coupons
CREATE TABLE IF NOT EXISTS coupons (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(40) NOT NULL,
    discount_type VARCHAR(20) NOT NULL,
    discount_value DECIMAL(19,4) NOT NULL,
    max_discount_amount DECIMAL(19,4) DEFAULT NULL,
    minimum_subtotal DECIMAL(19,4) NOT NULL DEFAULT 0.0000,
    starts_at DATETIME(6) DEFAULT NULL,
    ends_at DATETIME(6) DEFAULT NULL,
    max_redemptions INT DEFAULT NULL,
    max_per_customer INT DEFAULT NULL,
    redemption_count INT NOT NULL DEFAULT 0,
    active BIT NOT NULL DEFAULT b'1',
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_coupons_code UNIQUE (code),
    INDEX idx_coupons_active_dates (active, starts_at, ends_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Newsletter Subscriptions
CREATE TABLE IF NOT EXISTS newsletter_subscriptions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(191) NOT NULL,
    normalized_email VARCHAR(191) NOT NULL,
    status VARCHAR(32) NOT NULL,
    consent_source VARCHAR(100) DEFAULT NULL,
    consent_at DATETIME(6) DEFAULT NULL,
    confirm_token_hash CHAR(64) DEFAULT NULL,
    unsubscribe_token_hash CHAR(64) DEFAULT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_newsletter_normalized_email UNIQUE (normalized_email),
    INDEX idx_newsletter_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. Users
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    role_id BIGINT NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(191) NOT NULL,
    normalized_email VARCHAR(191) NOT NULL,
    phone VARCHAR(20) DEFAULT NULL,
    password_hash VARCHAR(255) NOT NULL,
    address VARCHAR(500) DEFAULT NULL,
    date_of_birth DATE DEFAULT NULL,
    status VARCHAR(20) NOT NULL,
    customer_group VARCHAR(20) NOT NULL,
    security_version BIGINT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_users_normalized_email UNIQUE (normalized_email),
    CONSTRAINT fk_users_role FOREIGN KEY (role_id) REFERENCES roles(id),
    INDEX idx_users_role (role_id),
    INDEX idx_users_status (status),
    INDEX idx_users_phone (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 8. Password Action Tokens
CREATE TABLE IF NOT EXISTS password_action_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    purpose VARCHAR(40) NOT NULL,
    token_hash CHAR(64) NOT NULL,
    pending_email VARCHAR(191) DEFAULT NULL,
    expires_at DATETIME(6) NOT NULL,
    used_at DATETIME(6) DEFAULT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_action_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_action_tokens_user FOREIGN KEY (user_id) REFERENCES users(id),
    INDEX idx_action_tokens_user_purpose (user_id, purpose),
    INDEX idx_action_tokens_expires (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 9. External Identities
CREATE TABLE IF NOT EXISTS external_identities (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    provider VARCHAR(40) NOT NULL,
    subject VARCHAR(191) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_external_identities UNIQUE (provider, subject),
    CONSTRAINT fk_external_identities_user FOREIGN KEY (user_id) REFERENCES users(id),
    INDEX idx_external_identities_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 10. Products
CREATE TABLE IF NOT EXISTS products (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    category_id BIGINT NOT NULL,
    code VARCHAR(40) NOT NULL,
    slug VARCHAR(160) NOT NULL,
    name VARCHAR(160) NOT NULL,
    short_description VARCHAR(255) DEFAULT NULL,
    description MEDIUMTEXT DEFAULT NULL,
    material VARCHAR(100) DEFAULT NULL,
    gender VARCHAR(20) NOT NULL,
    price DECIMAL(19,4) NOT NULL,
    compare_at_price DECIMAL(19,4) DEFAULT NULL,
    lifecycle_status VARCHAR(20) NOT NULL,
    is_demo BIT NOT NULL DEFAULT b'0',
    published_at DATETIME(6) DEFAULT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_products_code UNIQUE (code),
    CONSTRAINT uk_products_slug UNIQUE (slug),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories(id),
    INDEX idx_products_category (category_id),
    INDEX idx_products_lifecycle (lifecycle_status),
    INDEX idx_products_gender (gender),
    INDEX idx_products_price (price)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 11. Product Images
CREATE TABLE IF NOT EXISTS product_images (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    color_id BIGINT DEFAULT NULL,
    storage_key VARCHAR(255) NOT NULL,
    media_level VARCHAR(30) DEFAULT NULL,
    sprite_index TINYINT DEFAULT NULL,
    alt_text VARCHAR(255) DEFAULT NULL,
    position INT NOT NULL DEFAULT 0,
    is_primary BIT NOT NULL DEFAULT b'0',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_product_images_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_product_images_color FOREIGN KEY (color_id) REFERENCES colors(id),
    INDEX idx_product_images_product (product_id),
    INDEX idx_product_images_color (color_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 12. Product Variants
CREATE TABLE IF NOT EXISTS product_variants (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    color_id BIGINT NOT NULL,
    size_id BIGINT NOT NULL,
    sku VARCHAR(64) NOT NULL,
    stock_quantity INT NOT NULL DEFAULT 0,
    active BIT NOT NULL DEFAULT b'1',
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_variant_sku UNIQUE (sku),
    CONSTRAINT uk_product_color_size UNIQUE (product_id, color_id, size_id),
    CONSTRAINT fk_variants_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_variants_color FOREIGN KEY (color_id) REFERENCES colors(id),
    CONSTRAINT fk_variants_size FOREIGN KEY (size_id) REFERENCES sizes(id),
    INDEX idx_variant_product (product_id),
    INDEX idx_variant_color (color_id),
    INDEX idx_variant_size (size_id),
    INDEX idx_variant_sku (sku),
    INDEX idx_variant_active (active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 13. Email Outbox
CREATE TABLE IF NOT EXISTS email_outbox (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_key VARCHAR(140) NOT NULL,
    user_id BIGINT DEFAULT NULL,
    template_code VARCHAR(60) NOT NULL,
    recipient_email VARCHAR(191) NOT NULL,
    payload MEDIUMTEXT NOT NULL,
    status VARCHAR(30) NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    last_attempt_at DATETIME(6) DEFAULT NULL,
    last_error VARCHAR(1000) DEFAULT NULL,
    sent_at DATETIME(6) DEFAULT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_email_outbox_event_key UNIQUE (event_key),
    CONSTRAINT fk_email_outbox_user FOREIGN KEY (user_id) REFERENCES users(id),
    INDEX idx_email_outbox_status (status),
    INDEX idx_email_outbox_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 14. Contact Messages
CREATE TABLE IF NOT EXISTS contact_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(191) NOT NULL,
    phone VARCHAR(20) DEFAULT NULL,
    subject VARCHAR(160) NOT NULL,
    message MEDIUMTEXT NOT NULL,
    status VARCHAR(30) NOT NULL,
    handled_by BIGINT DEFAULT NULL,
    handled_at DATETIME(6) DEFAULT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_contact_messages_handler FOREIGN KEY (handled_by) REFERENCES users(id),
    INDEX idx_contact_messages_status (status),
    INDEX idx_contact_messages_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 15. Content Pages
CREATE TABLE IF NOT EXISTS content_pages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    slug VARCHAR(140) NOT NULL,
    title VARCHAR(160) NOT NULL,
    body MEDIUMTEXT NOT NULL,
    published BIT NOT NULL DEFAULT b'1',
    updated_by BIGINT DEFAULT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_content_pages_slug UNIQUE (slug),
    CONSTRAINT fk_content_pages_updater FOREIGN KEY (updated_by) REFERENCES users(id),
    INDEX idx_content_pages_published (published)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 16. Audit Logs
CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_id BIGINT DEFAULT NULL,
    action VARCHAR(60) NOT NULL,
    entity_type VARCHAR(60) NOT NULL,
    entity_id VARCHAR(80) NOT NULL,
    change_summary MEDIUMTEXT DEFAULT NULL,
    occurred_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_audit_logs_actor FOREIGN KEY (actor_id) REFERENCES users(id),
    INDEX idx_audit_logs_actor (actor_id),
    INDEX idx_audit_logs_entity (entity_type, entity_id),
    INDEX idx_audit_logs_occurred (occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 17. Wishlist Items
CREATE TABLE IF NOT EXISTS wishlist_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_wishlist_user_product UNIQUE (user_id, product_id),
    CONSTRAINT fk_wishlist_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_wishlist_product FOREIGN KEY (product_id) REFERENCES products(id),
    INDEX idx_wishlist_user (user_id),
    INDEX idx_wishlist_product (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 18. Orders
CREATE TABLE IF NOT EXISTS orders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_code VARCHAR(40) NOT NULL,
    user_id BIGINT NOT NULL,
    coupon_id BIGINT DEFAULT NULL,
    coupon_code_snapshot VARCHAR(40) DEFAULT NULL,
    recipient_name VARCHAR(120) NOT NULL,
    recipient_email VARCHAR(191) NOT NULL,
    recipient_phone VARCHAR(20) NOT NULL,
    shipping_address VARCHAR(500) NOT NULL,
    customer_note VARCHAR(500) DEFAULT NULL,
    status VARCHAR(32) NOT NULL,
    payment_method VARCHAR(32) NOT NULL,
    currency CHAR(3) NOT NULL DEFAULT 'VND',
    subtotal DECIMAL(19,4) NOT NULL,
    discount_amount DECIMAL(19,4) NOT NULL DEFAULT 0.0000,
    shipping_fee DECIMAL(19,4) NOT NULL DEFAULT 0.0000,
    total_amount DECIMAL(19,4) NOT NULL,
    free_shipping_threshold_snapshot DECIMAL(19,4) DEFAULT NULL,
    base_shipping_fee_snapshot DECIMAL(19,4) DEFAULT NULL,
    coupon_policy_snapshot VARCHAR(500) DEFAULT NULL,
    client_ordered_at DATETIME(6) DEFAULT NULL,
    ordered_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_orders_order_code UNIQUE (order_code),
    CONSTRAINT fk_orders_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_orders_coupon FOREIGN KEY (coupon_id) REFERENCES coupons(id),
    INDEX idx_orders_user (user_id),
    INDEX idx_orders_status (status),
    INDEX idx_orders_ordered_at (ordered_at),
    INDEX idx_orders_code (order_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 19. Order Status History
CREATE TABLE IF NOT EXISTS order_status_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    from_status VARCHAR(32) DEFAULT NULL,
    to_status VARCHAR(32) NOT NULL,
    actor_id BIGINT DEFAULT NULL,
    actor_name_snapshot VARCHAR(120) DEFAULT NULL,
    reason VARCHAR(500) DEFAULT NULL,
    occurred_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_order_history_order FOREIGN KEY (order_id) REFERENCES orders(id),
    CONSTRAINT fk_order_history_actor FOREIGN KEY (actor_id) REFERENCES users(id),
    INDEX idx_order_history_order (order_id),
    INDEX idx_order_history_occurred (occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 20. Inventory Movements
CREATE TABLE IF NOT EXISTS inventory_movements (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    variant_id BIGINT NOT NULL,
    order_id BIGINT DEFAULT NULL,
    delta_quantity INT NOT NULL,
    reason VARCHAR(255) DEFAULT NULL,
    operation_key VARCHAR(128) NOT NULL,
    actor_id BIGINT DEFAULT NULL,
    occurred_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_movement_operation_key UNIQUE (operation_key),
    CONSTRAINT fk_movement_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id),
    CONSTRAINT fk_movement_order FOREIGN KEY (order_id) REFERENCES orders(id),
    CONSTRAINT fk_movement_actor FOREIGN KEY (actor_id) REFERENCES users(id),
    INDEX idx_movement_variant (variant_id),
    INDEX idx_movement_order (order_id),
    INDEX idx_movement_actor (actor_id),
    INDEX idx_movement_occurred (occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 21. Order Requests (Idempotency)
CREATE TABLE IF NOT EXISTS order_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_fingerprint CHAR(64) NOT NULL,
    order_id BIGINT DEFAULT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    expires_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_order_requests_user_key UNIQUE (user_id, idempotency_key),
    CONSTRAINT fk_order_requests_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_order_requests_order FOREIGN KEY (order_id) REFERENCES orders(id),
    INDEX idx_order_requests_user (user_id),
    INDEX idx_order_requests_expires (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 22. Order Items
CREATE TABLE IF NOT EXISTS order_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    variant_id BIGINT DEFAULT NULL,
    product_code_snapshot VARCHAR(40) NOT NULL,
    sku_snapshot VARCHAR(64) NOT NULL,
    product_name_snapshot VARCHAR(160) NOT NULL,
    color_name_snapshot VARCHAR(80) NOT NULL,
    size_label_snapshot VARCHAR(20) NOT NULL,
    image_storage_key_snapshot VARCHAR(255) DEFAULT NULL,
    image_media_level_snapshot VARCHAR(30) DEFAULT NULL,
    image_sprite_index_snapshot TINYINT DEFAULT NULL,
    quantity INT NOT NULL,
    unit_price DECIMAL(19,4) NOT NULL,
    line_total DECIMAL(19,4) NOT NULL,
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders(id),
    CONSTRAINT fk_order_items_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id),
    INDEX idx_order_items_order (order_id),
    INDEX idx_order_items_variant (variant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 23. Coupon Redemptions
CREATE TABLE IF NOT EXISTS coupon_redemptions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    coupon_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    order_id BIGINT NOT NULL,
    discount_amount DECIMAL(19,4) NOT NULL,
    status VARCHAR(30) NOT NULL,
    redeemed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    reversed_at DATETIME(6) DEFAULT NULL,
    CONSTRAINT uk_coupon_redemption UNIQUE (coupon_id, order_id),
    CONSTRAINT fk_redemptions_coupon FOREIGN KEY (coupon_id) REFERENCES coupons(id),
    CONSTRAINT fk_redemptions_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_redemptions_order FOREIGN KEY (order_id) REFERENCES orders(id),
    INDEX idx_redemptions_user (user_id),
    INDEX idx_redemptions_order (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 24. Payments
CREATE TABLE IF NOT EXISTS payments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    method VARCHAR(32) NOT NULL,
    amount DECIMAL(19,4) NOT NULL,
    currency CHAR(3) NOT NULL DEFAULT 'VND',
    status VARCHAR(32) NOT NULL,
    payment_revision INT NOT NULL DEFAULT 0,
    reference VARCHAR(140) DEFAULT NULL,
    due_at DATETIME(6) DEFAULT NULL,
    confirmed_by BIGINT DEFAULT NULL,
    confirmed_at DATETIME(6) DEFAULT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_payment_order_id UNIQUE (order_id),
    CONSTRAINT fk_payments_order FOREIGN KEY (order_id) REFERENCES orders(id),
    CONSTRAINT fk_payments_confirmed_by FOREIGN KEY (confirmed_by) REFERENCES users(id),
    INDEX idx_payment_order (order_id),
    INDEX idx_payment_status (status),
    INDEX idx_payment_method (method),
    INDEX idx_payment_reference (reference)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 25. Refunds
CREATE TABLE IF NOT EXISTS refunds (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    payment_id BIGINT NOT NULL,
    operation_key VARCHAR(128) NOT NULL,
    amount DECIMAL(19,4) NOT NULL,
    status VARCHAR(32) NOT NULL,
    reason VARCHAR(500) DEFAULT NULL,
    reference VARCHAR(140) DEFAULT NULL,
    confirmed_by BIGINT DEFAULT NULL,
    confirmed_at DATETIME(6) DEFAULT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_refund_operation_key UNIQUE (operation_key),
    CONSTRAINT fk_refunds_payment FOREIGN KEY (payment_id) REFERENCES payments(id),
    CONSTRAINT fk_refunds_confirmed_by FOREIGN KEY (confirmed_by) REFERENCES users(id),
    INDEX idx_refund_payment (payment_id),
    INDEX idx_refund_status (status),
    INDEX idx_refund_confirmed_by (confirmed_by)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 26. Payment Events
CREATE TABLE IF NOT EXISTS payment_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    payment_id BIGINT NOT NULL,
    source VARCHAR(60) NOT NULL,
    external_event_key VARCHAR(140) NOT NULL,
    event_type VARCHAR(60) NOT NULL,
    amount DECIMAL(19,4) DEFAULT NULL,
    reference VARCHAR(140) DEFAULT NULL,
    payload MEDIUMTEXT DEFAULT NULL,
    processing_status VARCHAR(30) NOT NULL,
    received_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at DATETIME(6) DEFAULT NULL,
    CONSTRAINT uk_payment_events_source_key UNIQUE (source, external_event_key),
    CONSTRAINT fk_payment_events_payment FOREIGN KEY (payment_id) REFERENCES payments(id),
    INDEX idx_payment_events_payment (payment_id),
    INDEX idx_payment_events_status (processing_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 27. Reviews
CREATE TABLE IF NOT EXISTS reviews (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    order_item_id BIGINT NOT NULL,
    rating TINYINT NOT NULL,
    title VARCHAR(160) DEFAULT NULL,
    content MEDIUMTEXT DEFAULT NULL,
    status VARCHAR(30) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_reviews_order_item UNIQUE (order_item_id),
    CONSTRAINT fk_reviews_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_reviews_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_reviews_order_item FOREIGN KEY (order_item_id) REFERENCES order_items(id),
    INDEX idx_reviews_product (product_id),
    INDEX idx_reviews_user (user_id),
    INDEX idx_reviews_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
