-- Prerequisites: users, coupons, product_variants exist; Flyway is disabled by default.
-- Existing installations imported from soleva_mariadb.sql must baseline at version 1.

CREATE TABLE orders (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  order_code VARCHAR(50) NOT NULL,
  user_id BIGINT UNSIGNED NOT NULL,
  coupon_id BIGINT UNSIGNED NULL,
  coupon_code_snapshot VARCHAR(60) NULL,
  recipient_name VARCHAR(160) NOT NULL,
  recipient_email VARCHAR(254) NOT NULL,
  recipient_phone VARCHAR(30) NOT NULL,
  shipping_address VARCHAR(500) NOT NULL,
  customer_note VARCHAR(1000) NULL,
  status VARCHAR(32) NOT NULL DEFAULT 'PENDING_CONFIRMATION',
  payment_method VARCHAR(20) NOT NULL,
  currency CHAR(3) CHARACTER SET ascii NOT NULL DEFAULT 'VND',
  subtotal DECIMAL(19,0) NOT NULL,
  discount_amount DECIMAL(19,0) NOT NULL DEFAULT 0,
  shipping_fee DECIMAL(19,0) NOT NULL DEFAULT 0,
  total_amount DECIMAL(19,0) NOT NULL,
  free_shipping_threshold_snapshot DECIMAL(19,0) NOT NULL,
  base_shipping_fee_snapshot DECIMAL(19,0) NOT NULL,
  coupon_policy_snapshot LONGTEXT NULL,
  stock_restored_at DATETIME(6) NULL,
  ordered_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  version BIGINT UNSIGNED NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uq_orders_code (order_code),
  KEY ix_orders_user_date (user_id, ordered_at, id),
  KEY ix_orders_status_date (status, ordered_at, id),
  KEY ix_orders_coupon (coupon_id),
  CONSTRAINT fk_orders_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
  CONSTRAINT fk_orders_coupon FOREIGN KEY (coupon_id) REFERENCES coupons(id) ON DELETE RESTRICT,
  CONSTRAINT ck_orders_status CHECK (status IN ('PENDING_CONFIRMATION','CONFIRMED','SHIPPING','COMPLETED','CANCELLED')),
  CONSTRAINT ck_orders_payment_method CHECK (payment_method IN ('COD','BANK_QR')),
  CONSTRAINT ck_orders_money CHECK (subtotal >= 0 AND discount_amount >= 0 AND discount_amount <= subtotal
    AND shipping_fee >= 0 AND total_amount = subtotal - discount_amount + shipping_fee
    AND free_shipping_threshold_snapshot >= 0 AND base_shipping_fee_snapshot >= 0)
) ENGINE=InnoDB;

CREATE TABLE order_items (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  order_id BIGINT UNSIGNED NOT NULL,
  variant_id BIGINT UNSIGNED NOT NULL,
  product_code_snapshot VARCHAR(60) NOT NULL,
  sku_snapshot VARCHAR(100) NOT NULL,
  product_name_snapshot VARCHAR(180) NOT NULL,
  color_name_snapshot VARCHAR(80) NOT NULL,
  size_label_snapshot VARCHAR(30) NOT NULL,
  image_storage_key_snapshot VARCHAR(512) NULL,
  image_media_kind_snapshot VARCHAR(24) NULL,
  image_sprite_index_snapshot TINYINT UNSIGNED NULL,
  quantity INT NOT NULL,
  unit_price DECIMAL(19,0) NOT NULL,
  line_total DECIMAL(19,0) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_order_items_variant (order_id, variant_id),
  KEY ix_order_items_variant (variant_id),
  CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE RESTRICT,
  CONSTRAINT fk_order_items_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE RESTRICT,
  CONSTRAINT ck_order_items_money CHECK (quantity > 0 AND unit_price >= 0 AND line_total = quantity * unit_price)
) ENGINE=InnoDB;

CREATE TABLE order_status_history (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  order_id BIGINT UNSIGNED NOT NULL,
  from_status VARCHAR(32) NULL,
  to_status VARCHAR(32) NOT NULL,
  actor_id BIGINT UNSIGNED NULL,
  actor_name_snapshot VARCHAR(160) NULL,
  reason VARCHAR(1000) NULL,
  occurred_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  KEY ix_order_history_order_date (order_id, occurred_at, id),
  KEY ix_order_history_actor (actor_id),
  CONSTRAINT fk_order_history_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE RESTRICT,
  CONSTRAINT fk_order_history_actor FOREIGN KEY (actor_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE TABLE order_requests (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  idempotency_key VARCHAR(128) NOT NULL,
  request_fingerprint CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  order_id BIGINT UNSIGNED NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  expires_at DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_order_requests_user_key (user_id, idempotency_key),
  KEY ix_order_requests_expiry (expires_at),
  KEY ix_order_requests_order (order_id),
  CONSTRAINT fk_order_requests_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
  CONSTRAINT fk_order_requests_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE RESTRICT
) ENGINE=InnoDB;
