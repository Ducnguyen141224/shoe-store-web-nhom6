-- =========================================================================
-- SOLEVA Database Schema Migration (MariaDB / MySQL 8+)
-- Khởi tạo bảng biến thể, quản lý tồn kho và thanh toán (Phụ trách: Nguyễn Vũ Thành)
-- =========================================================================

CREATE TABLE IF NOT EXISTS product_variants (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    sku VARCHAR(64) NOT NULL,
    color_name VARCHAR(64) NOT NULL,
    color_hex VARCHAR(32) DEFAULT NULL,
    size INT NOT NULL,
    stock_quantity INT NOT NULL DEFAULT 0,
    version BIGINT DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_variant_sku UNIQUE (sku),
    CONSTRAINT uk_product_color_size UNIQUE (product_id, color_name, size),
    INDEX idx_variant_product (product_id),
    INDEX idx_variant_sku (sku)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS inventory_movements (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    variant_id BIGINT NOT NULL,
    order_id BIGINT DEFAULT NULL,
    order_code VARCHAR(64) DEFAULT NULL,
    quantity_delta INT NOT NULL,
    movement_type VARCHAR(32) NOT NULL,
    previous_stock INT NOT NULL,
    new_stock INT NOT NULL,
    operation_key VARCHAR(128) NOT NULL,
    reason VARCHAR(255) DEFAULT NULL,
    operated_by VARCHAR(64) DEFAULT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_movement_operation_key UNIQUE (operation_key),
    INDEX idx_movement_variant (variant_id),
    INDEX idx_movement_order (order_id),
    INDEX idx_movement_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS payments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    order_code VARCHAR(64) NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    payment_method VARCHAR(32) NOT NULL,
    payment_status VARCHAR(32) NOT NULL,
    transaction_reference VARCHAR(128) DEFAULT NULL,
    paid_at DATETIME(6) DEFAULT NULL,
    note VARCHAR(500) DEFAULT NULL,
    confirmed_by VARCHAR(64) DEFAULT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_payment_order_id UNIQUE (order_id),
    CONSTRAINT uk_payment_reference UNIQUE (transaction_reference),
    INDEX idx_payment_order_code (order_code),
    INDEX idx_payment_status (payment_status),
    INDEX idx_payment_method (payment_method)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS refunds (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    payment_id BIGINT NOT NULL,
    order_id BIGINT NOT NULL,
    order_code VARCHAR(64) NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    reason VARCHAR(500) DEFAULT NULL,
    proof_image_url VARCHAR(500) DEFAULT NULL,
    status VARCHAR(32) NOT NULL,
    processed_by VARCHAR(64) DEFAULT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    completed_at DATETIME(6) DEFAULT NULL,
    INDEX idx_refund_order (order_id),
    INDEX idx_refund_payment (payment_id),
    INDEX idx_refund_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
