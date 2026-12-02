-- SOLEVA / MariaDB 10.6+ (khuyến nghị 11.7+ nếu bật AI RAG Vector Store).
-- File 1/2: Tạo database `soleva` và toàn bộ 44 bảng (gộp V1..V25).
-- Đã gồm đổi hàng, hủy/trả hàng, hoàn tiền, giữ đơn QR 24h, đối soát khiếu nại, giỏ tài khoản, chat hỗ trợ trực tiếp và các bảng hỗ trợ AI.
-- Đã tổng hợp cấu trúc cuối cùng V1..V25; chỉ giữ 2 vai trò CUSTOMER và ADMIN; database mới chỉ chạy file 01 rồi file 02.
-- Chỉ dùng cho database trống/mới. Không chứa dữ liệu INSERT (xem 02_soleva_data.sql).
-- Cách chạy từ thư mục gốc repository (MariaDB CLI):
--   mariadb --default-character-set=utf8mb4 -u root -p < backend/database/01_soleva_schema.sql
-- Hoặc trong HeidiSQL: mở toàn bộ file này trong Query tab mới và nhấn F9.
-- Lưu ý:
-- - Không chạy lại vào database đang có sẵn bảng (CREATE TABLE sẽ dừng khi trùng bảng).
-- - Nếu database cũ thiếu thông tin tài khoản nhận hoàn, chỉ chạy khối NÂNG CẤP REFUNDS ở cuối file.
-- - Bảng vector AI `soleva_vectors_gemini_001_v1` sẽ được Spring AI tự tạo khi bật AI_RAG_ENABLED=true.
-- - Múi giờ chuẩn UTC DATETIME(6); tiền tệ VND lưu dạng DECIMAL(19,0).
-- - Giỏ Guest và báo giá nằm trong HttpSession; giỏ tài khoản lưu trong account_carts.

SET NAMES utf8mb4;
SET time_zone = '+00:00';

CREATE DATABASE IF NOT EXISTS soleva
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
USE soleva;

CREATE TABLE roles (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code VARCHAR(32) NOT NULL,
  name VARCHAR(100) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_roles_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE users (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  role_id BIGINT UNSIGNED NOT NULL,
  full_name VARCHAR(160) NOT NULL,
  email VARCHAR(254) NOT NULL,
  normalized_email VARCHAR(254) NOT NULL,
  phone VARCHAR(30) NULL,
  password_hash VARCHAR(255) NULL,
  address VARCHAR(500) NULL,
  date_of_birth DATE NULL,
  refund_bank_name VARCHAR(160) NULL,
  refund_account_number VARCHAR(40) NULL,
  refund_account_holder VARCHAR(160) NULL,
  status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
  customer_group VARCHAR(24) NOT NULL DEFAULT 'NEW',
  security_version BIGINT UNSIGNED NOT NULL DEFAULT 0,
  version BIGINT UNSIGNED NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_users_normalized_email (normalized_email),
  KEY ix_users_role_status (role_id, status),
  KEY ix_users_name (full_name),
  CONSTRAINT fk_users_role FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE RESTRICT,
  CONSTRAINT ck_users_status CHECK (status IN ('INVITED','ACTIVE','LOCKED')),
  CONSTRAINT ck_users_group CHECK (customer_group IN ('NEW','REGULAR','VIP'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE password_action_tokens (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  purpose VARCHAR(32) NOT NULL,
  token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  pending_email VARCHAR(254) NULL,
  expires_at DATETIME(6) NOT NULL,
  used_at DATETIME(6) NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_password_tokens_hash (token_hash),
  KEY ix_password_tokens_user_purpose (user_id, purpose, expires_at),
  CONSTRAINT fk_password_tokens_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT ck_password_tokens_purpose CHECK (purpose IN ('RESET_PASSWORD','ACCEPT_INVITATION','CHANGE_EMAIL'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE external_identities (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  provider VARCHAR(50) NOT NULL,
  subject VARCHAR(255) NOT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_external_provider_subject (provider, subject),
  KEY ix_external_user (user_id),
  CONSTRAINT fk_external_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE registration_challenges (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  full_name VARCHAR(160) NOT NULL,
  email VARCHAR(254) NOT NULL,
  normalized_email VARCHAR(254) NOT NULL,
  phone VARCHAR(30) NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  encrypted_code LONGTEXT NOT NULL,
  expires_at DATETIME(6) NOT NULL,
  last_sent_at DATETIME(6) NOT NULL,
  send_window_started_at DATETIME(6) NOT NULL,
  send_count INT UNSIGNED NOT NULL DEFAULT 1,
  attempts INT UNSIGNED NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_registration_email (normalized_email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE categories (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code VARCHAR(64) NOT NULL,
  slug VARCHAR(180) NOT NULL,
  name VARCHAR(160) NOT NULL,
  description VARCHAR(2000) NULL,
  active TINYINT(1) NOT NULL DEFAULT 1,
  display_order INT NOT NULL DEFAULT 0,
  version BIGINT UNSIGNED NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_categories_code (code),
  UNIQUE KEY uq_categories_slug (slug),
  KEY ix_categories_active_order (active, display_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE colors (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code VARCHAR(40) NOT NULL,
  name VARCHAR(80) NOT NULL,
  hex_value CHAR(7) CHARACTER SET ascii NOT NULL,
  active TINYINT(1) NOT NULL DEFAULT 1,
  version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uq_colors_code (code),
  CONSTRAINT ck_colors_hex CHECK (hex_value REGEXP '^#[0-9A-Fa-f]{6}$')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE sizes (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code VARCHAR(32) NOT NULL,
  label VARCHAR(32) NOT NULL,
  size_system VARCHAR(20) NOT NULL DEFAULT 'EU',
  sort_order DECIMAL(6,2) NOT NULL,
  active TINYINT(1) NOT NULL DEFAULT 1,
  version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uq_sizes_code (code),
  UNIQUE KEY uq_sizes_system_label (size_system, label)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE products (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  category_id BIGINT UNSIGNED NOT NULL,
  code VARCHAR(64) NOT NULL,
  slug VARCHAR(180) NOT NULL,
  name VARCHAR(200) NOT NULL,
  short_description VARCHAR(500) NULL,
  description TEXT NULL,
  material VARCHAR(1000) NULL,
  gender VARCHAR(16) NULL DEFAULT 'UNISEX',
  price DECIMAL(19,0) NULL,
  compare_at_price DECIMAL(19,0) NULL,
  lifecycle_status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
  is_demo TINYINT(1) NOT NULL DEFAULT 0,
  published_at DATETIME(6) NULL,
  version BIGINT UNSIGNED NOT NULL DEFAULT 0,
  catalog_revision BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_products_code (code),
  UNIQUE KEY uq_products_slug (slug),
  KEY ix_products_catalog (category_id, lifecycle_status, gender, price, id),
  KEY ix_products_published (published_at, id),
  KEY ix_products_name (name),
  CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE RESTRICT,
  CONSTRAINT ck_products_price CHECK (price >= 0 AND (compare_at_price IS NULL OR compare_at_price > price)),
  CONSTRAINT ck_products_gender CHECK (gender IN ('MALE','FEMALE','UNISEX')),
  CONSTRAINT ck_products_status CHECK (lifecycle_status IN ('DRAFT','ACTIVE','INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE product_variants (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  product_id BIGINT UNSIGNED NOT NULL,
  color_id BIGINT UNSIGNED NOT NULL,
  size_id BIGINT UNSIGNED NOT NULL,
  sku VARCHAR(100) NOT NULL,
  stock_quantity INT NOT NULL DEFAULT 0,
  stock_initialized BOOLEAN NOT NULL DEFAULT TRUE,
  active TINYINT(1) NOT NULL DEFAULT 1,
  version BIGINT UNSIGNED NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_variants_sku (sku),
  UNIQUE KEY uq_variants_combination (product_id, color_id, size_id),
  KEY ix_variants_filter (color_id, size_id, active, stock_quantity),
  KEY ix_variants_size (size_id),
  CONSTRAINT fk_variants_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE RESTRICT,
  CONSTRAINT fk_variants_color FOREIGN KEY (color_id) REFERENCES colors(id) ON DELETE RESTRICT,
  CONSTRAINT fk_variants_size FOREIGN KEY (size_id) REFERENCES sizes(id) ON DELETE RESTRICT,
  CONSTRAINT ck_variants_stock CHECK (stock_quantity >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE product_images (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  product_id BIGINT UNSIGNED NOT NULL,
  color_id BIGINT UNSIGNED NULL,
  storage_key VARCHAR(512) NOT NULL,
  media_kind VARCHAR(24) NOT NULL DEFAULT 'FILE',
  sprite_index TINYINT UNSIGNED NULL,
  alt_text VARCHAR(255) NOT NULL,
  position INT NOT NULL DEFAULT 0,
  is_primary TINYINT(1) NOT NULL DEFAULT 0,
  version BIGINT NOT NULL DEFAULT 0,
  content_type VARCHAR(100) NOT NULL DEFAULT 'image/webp',
  byte_size BIGINT NOT NULL DEFAULT 0,
  width INT NOT NULL DEFAULT 0,
  height INT NOT NULL DEFAULT 0,
  primary_product_id BIGINT UNSIGNED GENERATED ALWAYS AS
    (CASE WHEN is_primary = 1 THEN product_id ELSE NULL END) PERSISTENT,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_images_one_primary (primary_product_id),
  KEY ix_images_product_position (product_id, position),
  KEY ix_images_color (color_id),
  CONSTRAINT fk_images_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
  CONSTRAINT fk_images_color FOREIGN KEY (color_id) REFERENCES colors(id) ON DELETE RESTRICT,
  CONSTRAINT ck_images_kind CHECK (media_kind IN ('FILE','LOCAL_SPRITE')),
  CONSTRAINT ck_images_sprite CHECK ((media_kind = 'LOCAL_SPRITE' AND sprite_index BETWEEN 0 AND 3)
    OR (media_kind = 'FILE' AND sprite_index IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE coupons (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code VARCHAR(60) NOT NULL,
  discount_type VARCHAR(16) NOT NULL,
  discount_value DECIMAL(19,0) NOT NULL,
  max_discount_amount DECIMAL(19,0) NULL,
  minimum_subtotal DECIMAL(19,0) NOT NULL DEFAULT 0,
  starts_at DATETIME(6) NULL,
  ends_at DATETIME(6) NULL,
  max_redemptions INT NULL,
  max_per_customer INT NULL,
  redemption_count INT NOT NULL DEFAULT 0,
  active TINYINT(1) NOT NULL DEFAULT 0,
  version BIGINT UNSIGNED NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_coupons_code (code),
  CONSTRAINT ck_coupons_type CHECK (discount_type IN ('PERCENT','FIXED')),
  CONSTRAINT ck_coupons_values CHECK (discount_value > 0 AND minimum_subtotal >= 0
    AND (max_discount_amount IS NULL OR max_discount_amount >= 0)
    AND (max_redemptions IS NULL OR max_redemptions > 0)
    AND (max_per_customer IS NULL OR max_per_customer > 0)
    AND redemption_count >= 0),
  CONSTRAINT ck_coupons_percent CHECK (discount_type <> 'PERCENT' OR discount_value <= 100),
  CONSTRAINT ck_coupons_period CHECK (starts_at IS NULL OR ends_at IS NULL OR starts_at < ends_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
  shipping_carrier VARCHAR(80) NULL,
  tracking_code VARCHAR(80) NULL,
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE order_requests (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  idempotency_key VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE inventory_movements (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  variant_id BIGINT UNSIGNED NOT NULL,
  order_id BIGINT UNSIGNED NULL,
  delta_quantity INT NOT NULL,
  reason VARCHAR(40) NOT NULL,
  operation_key VARCHAR(128) NOT NULL,
  actor_id BIGINT UNSIGNED NULL,
  occurred_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_inventory_operation (operation_key),
  KEY ix_inventory_variant_date (variant_id, occurred_at, id),
  KEY ix_inventory_order (order_id),
  KEY ix_inventory_actor (actor_id),
  CONSTRAINT fk_inventory_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE CASCADE,
  CONSTRAINT fk_inventory_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE RESTRICT,
  CONSTRAINT fk_inventory_actor FOREIGN KEY (actor_id) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT ck_inventory_delta CHECK (delta_quantity <> 0),
  CONSTRAINT ck_inventory_reason CHECK (reason IN ('INITIAL','ADJUSTMENT','ORDER_PLACED','ORDER_ITEM_EDIT','ORDER_CANCELLED','EXCHANGE_OUT','EXCHANGE_RETURN','RETURN_RECEIVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE coupon_redemptions (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  coupon_id BIGINT UNSIGNED NOT NULL,
  user_id BIGINT UNSIGNED NOT NULL,
  order_id BIGINT UNSIGNED NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'USED',
  discount_amount DECIMAL(19,0) NOT NULL,
  redeemed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  reversed_at DATETIME(6) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_coupon_redemption_order (order_id),
  KEY ix_coupon_redemption_limit (coupon_id, user_id, status),
  CONSTRAINT fk_redemption_coupon FOREIGN KEY (coupon_id) REFERENCES coupons(id) ON DELETE RESTRICT,
  CONSTRAINT fk_redemption_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
  CONSTRAINT fk_redemption_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE RESTRICT,
  CONSTRAINT ck_redemption_status CHECK (status IN ('USED','REVERSED')),
  CONSTRAINT ck_redemption_discount CHECK (discount_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE payments (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  order_id BIGINT UNSIGNED NOT NULL,
  method VARCHAR(20) NOT NULL,
  amount DECIMAL(19,0) NOT NULL,
  currency CHAR(3) CHARACTER SET ascii NOT NULL DEFAULT 'VND',
  status VARCHAR(24) NOT NULL DEFAULT 'UNPAID',
  payment_revision INT UNSIGNED NOT NULL DEFAULT 0,
  reference VARCHAR(120) NULL,
  due_at DATETIME(6) NULL,
  cancel_after_at DATETIME(6) NULL,
  claim_status VARCHAR(24) NULL,
  claim_reference VARCHAR(140) NULL,
  claim_note VARCHAR(500) NULL,
  claim_staff_note VARCHAR(500) NULL,
  claimed_at DATETIME(6) NULL,
  confirmed_by BIGINT UNSIGNED NULL,
  confirmed_at DATETIME(6) NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  version BIGINT UNSIGNED NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uq_payments_order (order_id),
  UNIQUE KEY uq_payments_reference (reference),
  KEY ix_payments_status_due (status, due_at),
  KEY ix_payments_confirmer (confirmed_by),
  CONSTRAINT fk_payments_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE RESTRICT,
  CONSTRAINT fk_payments_confirmer FOREIGN KEY (confirmed_by) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT ck_payments_method CHECK (method IN ('COD','BANK_QR')),
  CONSTRAINT ck_payments_status CHECK (status IN ('UNPAID','PAID','REFUND_PENDING','PARTIALLY_REFUNDED','REFUNDED','CANCELLED')),
  CONSTRAINT ck_payments_amount CHECK (amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE payment_events (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  payment_id BIGINT UNSIGNED NOT NULL,
  source VARCHAR(40) NOT NULL,
  external_event_key VARCHAR(160) NOT NULL,
  event_type VARCHAR(80) NOT NULL,
  amount DECIMAL(19,0) NULL,
  reference VARCHAR(160) NULL,
  payload LONGTEXT NULL,
  processing_status VARCHAR(20) NOT NULL DEFAULT 'RECEIVED',
  received_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  processed_at DATETIME(6) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_payment_event_source_key (source, external_event_key),
  KEY ix_payment_events_payment (payment_id, received_at),
  CONSTRAINT fk_payment_events_payment FOREIGN KEY (payment_id) REFERENCES payments(id) ON DELETE RESTRICT,
  CONSTRAINT ck_payment_events_status CHECK (processing_status IN ('RECEIVED','PROCESSED','REJECTED')),
  CONSTRAINT ck_payment_events_amount CHECK (amount IS NULL OR amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE refunds (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  payment_id BIGINT UNSIGNED NOT NULL,
  bank_name VARCHAR(160) NULL,
  account_number VARCHAR(40) NULL,
  account_holder VARCHAR(160) NULL,
  bank_account_updated_at DATETIME(6) NULL,
  version BIGINT NOT NULL DEFAULT 0,
  operation_key VARCHAR(128) NOT NULL,
  amount DECIMAL(19,0) NOT NULL,
  status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
  reason VARCHAR(1000) NOT NULL,
  reference VARCHAR(160) NULL,
  confirmed_by BIGINT UNSIGNED NULL,
  confirmed_at DATETIME(6) NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_refunds_operation (operation_key),
  KEY ix_refunds_payment (payment_id),
  KEY ix_refunds_confirmer (confirmed_by),
  CONSTRAINT fk_refunds_payment FOREIGN KEY (payment_id) REFERENCES payments(id) ON DELETE RESTRICT,
  CONSTRAINT fk_refunds_confirmer FOREIGN KEY (confirmed_by) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT ck_refunds_amount CHECK (amount > 0),
  CONSTRAINT ck_refunds_status CHECK (status IN ('PENDING','COMPLETED','FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE wishlist_items (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_wishlist_user_product (user_id, product_id),
  KEY ix_wishlist_product (product_id),
  CONSTRAINT fk_wishlist_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_wishlist_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE reviews (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  order_item_id BIGINT UNSIGNED NOT NULL,
  rating TINYINT UNSIGNED NOT NULL,
  title VARCHAR(180) NULL,
  content TEXT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_reviews_order_item (order_item_id),
  KEY ix_reviews_product_status (product_id, status, created_at),
  KEY ix_reviews_user (user_id),
  CONSTRAINT fk_reviews_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
  CONSTRAINT fk_reviews_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE RESTRICT,
  CONSTRAINT fk_reviews_order_item FOREIGN KEY (order_item_id) REFERENCES order_items(id) ON DELETE RESTRICT,
  CONSTRAINT ck_reviews_rating CHECK (rating BETWEEN 1 AND 5),
  CONSTRAINT ck_reviews_status CHECK (status IN ('PENDING','APPROVED','REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE email_outbox (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  event_key VARCHAR(160) NOT NULL,
  user_id BIGINT UNSIGNED NULL,
  template_code VARCHAR(80) NOT NULL,
  recipient_email VARCHAR(254) NOT NULL,
  payload LONGTEXT NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  attempts INT UNSIGNED NOT NULL DEFAULT 0,
  next_attempt_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  last_error VARCHAR(2000) NULL,
  sent_at DATETIME(6) NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_email_outbox_event (event_key),
  KEY ix_email_outbox_worker (status, next_attempt_at, id),
  KEY ix_email_outbox_user (user_id),
  CONSTRAINT fk_email_outbox_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT ck_email_outbox_status CHECK (status IN ('PENDING','SENDING','SENT','FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE newsletter_subscriptions (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  email VARCHAR(254) NOT NULL,
  normalized_email VARCHAR(254) NOT NULL,
  status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
  consent_source VARCHAR(100) NOT NULL,
  consent_at DATETIME(6) NULL,
  version BIGINT NOT NULL DEFAULT 0,
  confirm_token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
  confirm_expires_at DATETIME(6) NULL,
  unsubscribe_token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_newsletter_email (normalized_email),
  UNIQUE KEY uq_newsletter_confirm_token (confirm_token_hash),
  UNIQUE KEY uq_newsletter_unsubscribe_token (unsubscribe_token_hash),
  CONSTRAINT ck_newsletter_status CHECK (status IN ('PENDING','ACTIVE','UNSUBSCRIBED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE contact_messages (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  name VARCHAR(160) NOT NULL,
  email VARCHAR(254) NOT NULL,
  phone VARCHAR(30) NULL,
  subject VARCHAR(180) NOT NULL,
  message TEXT NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'NEW',
  handled_by BIGINT UNSIGNED NULL,
  handled_at DATETIME(6) NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  KEY ix_contact_status_date (status, created_at),
  KEY ix_contact_handler (handled_by),
  CONSTRAINT fk_contact_handler FOREIGN KEY (handled_by) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT ck_contact_status CHECK (status IN ('NEW','IN_PROGRESS','RESOLVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE content_pages (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  slug VARCHAR(180) NOT NULL,
  title VARCHAR(200) NOT NULL,
  body LONGTEXT NOT NULL,
  published TINYINT(1) NOT NULL DEFAULT 0,
  updated_by BIGINT UNSIGNED NULL,
  version BIGINT UNSIGNED NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_content_pages_slug (slug),
  KEY ix_content_pages_editor (updated_by),
  CONSTRAINT fk_content_pages_editor FOREIGN KEY (updated_by) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE audit_logs (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  actor_id BIGINT UNSIGNED NULL,
  action VARCHAR(100) NOT NULL,
  entity_type VARCHAR(80) NOT NULL,
  entity_id VARCHAR(80) NOT NULL,
  change_summary LONGTEXT NULL,
  occurred_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  KEY ix_audit_entity_date (entity_type, entity_id, occurred_at),
  KEY ix_audit_actor_date (actor_id, occurred_at),
  CONSTRAINT fk_audit_actor FOREIGN KEY (actor_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Tracking tương tác sản phẩm cho Sole AI cá nhân hóa (migration V6).
CREATE TABLE user_interaction_events (
  id CHAR(36) NOT NULL PRIMARY KEY,
  user_id BIGINT NOT NULL,
  event_type VARCHAR(32) NOT NULL,
  product_id BIGINT NOT NULL,
  occurred_at DATETIME(6) NOT NULL,
  INDEX idx_interaction_time_type (occurred_at, event_type),
  INDEX idx_interaction_user_time (user_id, occurred_at),
  INDEX idx_interaction_product (product_id, event_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Lưu hội thoại và kết quả gợi ý gần nhất theo tài khoản (migration V7).
CREATE TABLE assistant_conversations (
  user_id BIGINT NOT NULL,
  conversation_id CHAR(36) NOT NULL,
  deleted BOOLEAN NOT NULL DEFAULT FALSE,
  PRIMARY KEY(user_id,conversation_id),
  revision BIGINT NOT NULL DEFAULT 0,
  state_json LONGTEXT NOT NULL CHECK (JSON_VALID(state_json)),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Lưu bản nháp báo giá và đơn hàng đã tạo từ Sole AI (migration V7).
CREATE TABLE assistant_order_drafts (
  id CHAR(36) NOT NULL PRIMARY KEY,
  user_id BIGINT NOT NULL,
  selection_id CHAR(36) NOT NULL,
  payload_json LONGTEXT NOT NULL CHECK (JSON_VALID(payload_json)),
  order_id BIGINT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  INDEX idx_assistant_draft_owner (user_id, selection_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Hàng đợi đồng bộ catalog AI RAG (migration V8).
CREATE TABLE assistant_catalog_sync_jobs (
  product_id BIGINT NOT NULL PRIMARY KEY,
  revision BIGINT NOT NULL DEFAULT 1,
  pending BOOLEAN NOT NULL DEFAULT TRUE,
  force_refresh BOOLEAN NOT NULL DEFAULT FALSE,
  attempts INT NOT NULL DEFAULT 0,
  next_attempt_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  lock_token CHAR(36) NULL,
  locked_until DATETIME(6) NULL,
  indexed_hash CHAR(64) NULL,
  last_error_code VARCHAR(100) NULL,
  last_synced_at DATETIME(6) NULL,
  INDEX idx_assistant_sync_due (pending, next_attempt_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- V9: Khuyến mãi sản phẩm theo đợt.
-- Additive migration: preserve existing catalog, carts and order price snapshots.
CREATE TABLE promotions (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(160) NOT NULL,
    discount_type VARCHAR(16) NOT NULL,
    discount_value DECIMAL(19,0) NOT NULL,
    starts_at DATETIME(6) NOT NULL,
    ends_at DATETIME(6) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    INDEX idx_promotions_active_time (active, starts_at, ends_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE promotion_products (
    promotion_id BIGINT NOT NULL,
    product_id BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (promotion_id, product_id),
    INDEX idx_promotion_product (product_id),
    CONSTRAINT fk_promotion_campaign FOREIGN KEY (promotion_id) REFERENCES promotions(id) ON DELETE CASCADE,
    CONSTRAINT fk_promotion_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- V10: Requests, processing history and auditable stock movements for exchanges.
CREATE TABLE exchange_requests (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  request_key CHAR(36) NOT NULL,
  user_id BIGINT UNSIGNED NOT NULL,
  order_id BIGINT UNSIGNED NOT NULL,
  order_item_id BIGINT UNSIGNED NOT NULL,
  replacement_variant_id BIGINT UNSIGNED NOT NULL,
  quantity INT NOT NULL,
  reason VARCHAR(1000) NOT NULL,
  status VARCHAR(24) NOT NULL DEFAULT 'REQUESTED',
  staff_note VARCHAR(1000) NULL,
  processed_by BIGINT UNSIGNED NULL,
  restock_returned BOOLEAN NOT NULL DEFAULT FALSE,
  reserve_expires_at DATETIME(6) NULL,
  return_carrier VARCHAR(80) NULL,
  return_tracking_code VARCHAR(80) NULL,
  return_shipped_at DATETIME(6) NULL,
  outbound_carrier VARCHAR(80) NULL,
  outbound_tracking_code VARCHAR(80) NULL,
  version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  UNIQUE KEY uq_exchange_request_key (user_id,request_key),
  KEY ix_exchange_user (user_id,created_at),
  KEY ix_exchange_status (status,created_at),
  KEY ix_exchange_item (order_item_id,status),
  KEY ix_exchange_approved_expiry (status,reserve_expires_at),
  CONSTRAINT fk_exchange_user FOREIGN KEY(user_id) REFERENCES users(id),
  CONSTRAINT fk_exchange_order FOREIGN KEY(order_id) REFERENCES orders(id),
  CONSTRAINT fk_exchange_item FOREIGN KEY(order_item_id) REFERENCES order_items(id),
  CONSTRAINT fk_exchange_variant FOREIGN KEY(replacement_variant_id) REFERENCES product_variants(id),
  CONSTRAINT fk_exchange_operator FOREIGN KEY(processed_by) REFERENCES users(id),
  CONSTRAINT ck_exchange_quantity CHECK(quantity BETWEEN 1 AND 999),
  CONSTRAINT ck_exchange_status CHECK(status IN ('REQUESTED','APPROVED','REJECTED','COMPLETED','CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE exchange_events (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  exchange_id BIGINT UNSIGNED NOT NULL,
  actor_id BIGINT UNSIGNED NOT NULL,
  status VARCHAR(24) NOT NULL,
  note VARCHAR(1000) NOT NULL,
  occurred_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  KEY ix_exchange_event (exchange_id,id),
  CONSTRAINT fk_exchange_event_request FOREIGN KEY(exchange_id) REFERENCES exchange_requests(id),
  CONSTRAINT fk_exchange_event_actor FOREIGN KEY(actor_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- V11: purchase state per conversation and durable export to MongoDB.
CREATE TABLE assistant_chat_accounts (
    user_id BIGINT NOT NULL PRIMARY KEY,
    conversation_id CHAR(36) NOT NULL,
    revision BIGINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE assistant_history_outbox (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    conversation_id CHAR(36) NOT NULL,
    revision BIGINT NOT NULL,
    payload_json LONGTEXT NOT NULL CHECK(JSON_VALID(payload_json)),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    attempts INT NOT NULL DEFAULT 0,
    next_attempt_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    delivered_at DATETIME(6) NULL,
    INDEX ix_history_due(delivered_at,next_attempt_at,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Durable selections only; Guest carts and signed checkout quotes stay in HttpSession.
CREATE TABLE account_carts (
    user_id BIGINT UNSIGNED NOT NULL,
    state_json LONGTEXT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id),
    CONSTRAINT fk_account_cart_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT ck_account_cart_json CHECK (JSON_VALID(state_json))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
-- Additive upgrade: requests to cancel an order or return selected purchased units.
CREATE TABLE after_sales_requests (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  request_key CHAR(36) NOT NULL,
  request_type VARCHAR(12) NOT NULL,
  user_id BIGINT UNSIGNED NOT NULL,
  order_id BIGINT UNSIGNED NOT NULL,
  order_item_id BIGINT UNSIGNED NULL,
  quantity INT NULL,
  reason VARCHAR(1000) NOT NULL,
  status VARCHAR(24) NOT NULL DEFAULT 'REQUESTED',
  refund_amount DECIMAL(19,0) NOT NULL DEFAULT 0,
  refund_id BIGINT UNSIGNED NULL,
  staff_note VARCHAR(1000) NULL,
  processed_by BIGINT UNSIGNED NULL,
  restock_returned BOOLEAN NOT NULL DEFAULT FALSE,
  refund_bank_name VARCHAR(160) NULL,
  refund_account_number VARCHAR(40) NULL,
  refund_account_holder VARCHAR(160) NULL,
  return_carrier VARCHAR(80) NULL,
  return_tracking_code VARCHAR(80) NULL,
  return_shipped_at DATETIME(6) NULL,
  version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  active_cancel_order BIGINT UNSIGNED GENERATED ALWAYS AS
    (CASE WHEN request_type='CANCEL' AND status='REQUESTED' THEN order_id ELSE NULL END) PERSISTENT,
  UNIQUE KEY uq_after_sales_key(user_id,request_key),
  UNIQUE KEY uq_after_sales_active_cancel(active_cancel_order),
  KEY ix_after_sales_queue(request_type,status,created_at),
  KEY ix_after_sales_item(order_item_id,status),
  CONSTRAINT fk_after_sales_user FOREIGN KEY(user_id) REFERENCES users(id),
  CONSTRAINT fk_after_sales_order FOREIGN KEY(order_id) REFERENCES orders(id),
  CONSTRAINT fk_after_sales_item FOREIGN KEY(order_item_id) REFERENCES order_items(id),
  CONSTRAINT fk_after_sales_refund FOREIGN KEY(refund_id) REFERENCES refunds(id),
  CONSTRAINT fk_after_sales_operator FOREIGN KEY(processed_by) REFERENCES users(id),
  CONSTRAINT ck_after_sales_type CHECK(request_type IN ('CANCEL','RETURN')),
  CONSTRAINT ck_after_sales_status CHECK(status IN ('REQUESTED','APPROVED','REJECTED','COMPLETED','CANCELLED')),
  CONSTRAINT ck_after_sales_amount CHECK(refund_amount>=0),
  CONSTRAINT ck_after_sales_item CHECK(
    (request_type='CANCEL' AND order_item_id IS NULL AND quantity IS NULL)
    OR (request_type='RETURN' AND order_item_id IS NOT NULL AND quantity BETWEEN 1 AND 999))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE after_sales_events (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  request_id BIGINT UNSIGNED NOT NULL,
  actor_id BIGINT UNSIGNED NOT NULL,
  status VARCHAR(24) NOT NULL,
  note VARCHAR(1000) NOT NULL,
  occurred_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  KEY ix_after_sales_event(request_id,id),
  CONSTRAINT fk_after_sales_event_request FOREIGN KEY(request_id) REFERENCES after_sales_requests(id),
  CONSTRAINT fk_after_sales_event_actor FOREIGN KEY(actor_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE catalog_code_sequences (
  sequence_name VARCHAR(40) NOT NULL PRIMARY KEY,
  last_value BIGINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- NÂNG CẤP REFUNDS (V17): có thể chạy riêng trên database cũ, giữ nguyên dữ liệu.
-- Tài khoản nhận hoàn do khách cung cấp; version chống ghi đè khi nhiều phiên cùng xử lý.
ALTER TABLE refunds
  ADD COLUMN IF NOT EXISTS bank_name VARCHAR(160) NULL,
  ADD COLUMN IF NOT EXISTS account_number VARCHAR(40) NULL,
  ADD COLUMN IF NOT EXISTS account_holder VARCHAR(160) NULL,
  ADD COLUMN IF NOT EXISTS bank_account_updated_at DATETIME(6) NULL,
  ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

-- NÂNG CẤP QR HOLD, KHIẾU NẠI & HẬU MÃI (V18..V20): có thể chạy riêng trên database cũ, giữ nguyên dữ liệu.
ALTER TABLE users
  ADD COLUMN IF NOT EXISTS refund_bank_name VARCHAR(160) NULL,
  ADD COLUMN IF NOT EXISTS refund_account_number VARCHAR(40) NULL,
  ADD COLUMN IF NOT EXISTS refund_account_holder VARCHAR(160) NULL;

ALTER TABLE orders
  ADD COLUMN IF NOT EXISTS shipping_carrier VARCHAR(80) NULL,
  ADD COLUMN IF NOT EXISTS tracking_code VARCHAR(80) NULL;

ALTER TABLE payments
  ADD COLUMN IF NOT EXISTS cancel_after_at DATETIME(6) NULL,
  ADD COLUMN IF NOT EXISTS claim_status VARCHAR(24) NULL,
  ADD COLUMN IF NOT EXISTS claim_reference VARCHAR(140) NULL,
  ADD COLUMN IF NOT EXISTS claim_note VARCHAR(500) NULL,
  ADD COLUMN IF NOT EXISTS claim_staff_note VARCHAR(500) NULL,
  ADD COLUMN IF NOT EXISTS claimed_at DATETIME(6) NULL;

UPDATE payments
SET cancel_after_at = DATE_ADD(created_at, INTERVAL 24 HOUR)
WHERE method = 'BANK_QR' AND status = 'UNPAID' AND cancel_after_at IS NULL;

ALTER TABLE after_sales_requests
  ADD COLUMN IF NOT EXISTS refund_bank_name VARCHAR(160) NULL,
  ADD COLUMN IF NOT EXISTS refund_account_number VARCHAR(40) NULL,
  ADD COLUMN IF NOT EXISTS refund_account_holder VARCHAR(160) NULL,
  ADD COLUMN IF NOT EXISTS return_carrier VARCHAR(80) NULL,
  ADD COLUMN IF NOT EXISTS return_tracking_code VARCHAR(80) NULL,
  ADD COLUMN IF NOT EXISTS return_shipped_at DATETIME(6) NULL;

ALTER TABLE exchange_requests
  ADD COLUMN IF NOT EXISTS return_carrier VARCHAR(80) NULL,
  ADD COLUMN IF NOT EXISTS return_tracking_code VARCHAR(80) NULL,
  ADD COLUMN IF NOT EXISTS return_shipped_at DATETIME(6) NULL,
  ADD COLUMN IF NOT EXISTS outbound_carrier VARCHAR(80) NULL,
  ADD COLUMN IF NOT EXISTS outbound_tracking_code VARCHAR(80) NULL;

-- NÂNG CẤP V21: Gỡ bỏ vai trò STAFF, chỉ giữ CUSTOMER và ADMIN.
DELETE u FROM users u
JOIN roles r ON r.id = u.role_id
WHERE (r.code = 'STAFF' OR u.normalized_email = 'staff@soleva.test')
  AND NOT EXISTS (SELECT 1 FROM orders o WHERE o.user_id = u.id)
  AND NOT EXISTS (SELECT 1 FROM order_requests oq WHERE oq.user_id = u.id)
  AND NOT EXISTS (SELECT 1 FROM coupon_redemptions cr WHERE cr.user_id = u.id)
  AND NOT EXISTS (SELECT 1 FROM reviews rv WHERE rv.user_id = u.id)
  AND NOT EXISTS (SELECT 1 FROM exchange_requests ex WHERE ex.user_id = u.id OR ex.processed_by = u.id)
  AND NOT EXISTS (SELECT 1 FROM after_sales_requests asr WHERE asr.user_id = u.id OR asr.processed_by = u.id)
  AND NOT EXISTS (SELECT 1 FROM exchange_events ee WHERE ee.actor_id = u.id)
  AND NOT EXISTS (SELECT 1 FROM after_sales_events ae WHERE ae.actor_id = u.id);

DELETE FROM roles WHERE code = 'STAFF';

-- V22: exchange shipment, customer receipt and received-item lineage.
-- Shipment and receipt are separate. Each new exchange consumes one received lot.
ALTER TABLE exchange_requests
  ADD COLUMN IF NOT EXISTS source_exchange_id BIGINT UNSIGNED NULL,
  ADD COLUMN IF NOT EXISTS source_variant_id BIGINT UNSIGNED NULL,
  ADD COLUMN IF NOT EXISTS outbound_shipped_at DATETIME(6) NULL,
  ADD COLUMN IF NOT EXISTS received_at DATETIME(6) NULL;

UPDATE exchange_requests e JOIN order_items i ON i.id=e.order_item_id
SET e.source_variant_id=i.variant_id,e.updated_at=e.updated_at WHERE e.source_variant_id IS NULL;
-- Preserve closed legacy requests; their old completion date remains the baseline.
UPDATE exchange_requests SET received_at=updated_at,updated_at=updated_at
WHERE status='COMPLETED' AND received_at IS NULL;

ALTER TABLE exchange_requests
  MODIFY source_variant_id BIGINT UNSIGNED NOT NULL,
  ADD INDEX IF NOT EXISTS ix_exchange_source (order_item_id,source_exchange_id,status);
ALTER TABLE exchange_requests DROP CONSTRAINT IF EXISTS ck_exchange_status;
ALTER TABLE exchange_requests ADD CONSTRAINT ck_exchange_status CHECK
  (status IN ('REQUESTED','APPROVED','SHIPPING','DELIVERY_FAILED','REJECTED','COMPLETED','CANCELLED'));

ALTER TABLE after_sales_requests
  ADD COLUMN IF NOT EXISTS source_exchange_id BIGINT UNSIGNED NULL,
  ADD COLUMN IF NOT EXISTS return_variant_id BIGINT UNSIGNED NULL,
  ADD INDEX IF NOT EXISTS ix_return_source (order_item_id,source_exchange_id,status);
UPDATE after_sales_requests a JOIN order_items i ON i.id=a.order_item_id
SET a.return_variant_id=i.variant_id,a.updated_at=a.updated_at WHERE a.request_type='RETURN' AND a.return_variant_id IS NULL;

-- V23: automatic exchange receipt after 14 days in transit.
-- NULL actor means a system action, not a customer or administrator confirmation.
ALTER TABLE exchange_events MODIFY actor_id BIGINT UNSIGNED NULL;
ALTER TABLE exchange_requests
  ADD INDEX IF NOT EXISTS ix_exchange_shipping_receipt (status,outbound_shipped_at,id);

-- V24: real-time customer-to-store support chat conversations and messages.
CREATE TABLE IF NOT EXISTS support_conversations (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  customer_id BIGINT UNSIGNED NOT NULL,
  last_message_preview VARCHAR(240) NULL,
  last_sender_role VARCHAR(16) NULL,
  last_message_at DATETIME(6) NULL,
  unread_for_admin INT NOT NULL DEFAULT 0,
  unread_for_customer INT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  UNIQUE KEY uq_support_conv_customer (customer_id),
  KEY ix_support_conv_last_msg (last_message_at, id),
  KEY ix_support_conv_admin_unread (unread_for_admin, last_message_at),
  CONSTRAINT fk_support_conv_customer FOREIGN KEY (customer_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT ck_support_conv_sender_role CHECK (last_sender_role IS NULL OR last_sender_role IN ('CUSTOMER', 'ADMIN')),
  CONSTRAINT ck_support_conv_unread CHECK (unread_for_admin >= 0 AND unread_for_customer >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS support_messages (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  conversation_id BIGINT UNSIGNED NOT NULL,
  sender_id BIGINT UNSIGNED NOT NULL,
  sender_role VARCHAR(16) NOT NULL,
  content VARCHAR(2000) NOT NULL,
  product_id BIGINT UNSIGNED NULL,
  product_name VARCHAR(200) NULL,
  product_slug VARCHAR(180) NULL,
  product_price DECIMAL(19,0) NULL,
  product_image_url VARCHAR(500) NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  read_at DATETIME(6) NULL,
  KEY ix_support_msg_conv_id (conversation_id, id),
  KEY ix_support_msg_conv_unread (conversation_id, sender_role, read_at),
  CONSTRAINT fk_support_msg_conversation FOREIGN KEY (conversation_id) REFERENCES support_conversations(id) ON DELETE CASCADE,
  CONSTRAINT fk_support_msg_sender FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE RESTRICT,
  CONSTRAINT fk_support_msg_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE SET NULL,
  CONSTRAINT ck_support_msg_sender_role CHECK (sender_role IN ('CUSTOMER', 'ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- V25: customer evidence images (1-5 photos) and two-way carrier webhook tracking for exchanges & returns.
ALTER TABLE exchange_requests
  ADD COLUMN IF NOT EXISTS evidence_images_json LONGTEXT NULL CHECK (evidence_images_json IS NULL OR JSON_VALID(evidence_images_json)),
  ADD COLUMN IF NOT EXISTS return_delivery_status VARCHAR(24) NULL,
  ADD COLUMN IF NOT EXISTS return_delivered_at DATETIME(6) NULL,
  ADD COLUMN IF NOT EXISTS outbound_delivery_status VARCHAR(24) NULL,
  ADD INDEX IF NOT EXISTS ix_exchange_return_tracking (return_tracking_code),
  ADD INDEX IF NOT EXISTS ix_exchange_outbound_tracking (outbound_tracking_code);

ALTER TABLE exchange_requests DROP CONSTRAINT IF EXISTS ck_exchange_return_delivery_status;
ALTER TABLE exchange_requests ADD CONSTRAINT ck_exchange_return_delivery_status
  CHECK (return_delivery_status IS NULL OR return_delivery_status IN ('AWAITING_PICKUP','IN_TRANSIT','DELIVERED_TO_SHOP','PICKUP_FAILED'));

ALTER TABLE exchange_requests DROP CONSTRAINT IF EXISTS ck_exchange_outbound_delivery_status;
ALTER TABLE exchange_requests ADD CONSTRAINT ck_exchange_outbound_delivery_status
  CHECK (outbound_delivery_status IS NULL OR outbound_delivery_status IN ('AWAITING_PICKUP','IN_TRANSIT','DELIVERED','RETURNED_TO_SHOP'));

ALTER TABLE exchange_events
  ADD COLUMN IF NOT EXISTS actor_name_override VARCHAR(160) NULL;

ALTER TABLE after_sales_requests
  ADD COLUMN IF NOT EXISTS evidence_images_json LONGTEXT NULL CHECK (evidence_images_json IS NULL OR JSON_VALID(evidence_images_json)),
  ADD COLUMN IF NOT EXISTS return_delivery_status VARCHAR(24) NULL,
  ADD COLUMN IF NOT EXISTS return_delivered_at DATETIME(6) NULL,
  ADD INDEX IF NOT EXISTS ix_after_sales_return_tracking (return_tracking_code);

ALTER TABLE after_sales_requests DROP CONSTRAINT IF EXISTS ck_after_sales_return_delivery_status;
ALTER TABLE after_sales_requests ADD CONSTRAINT ck_after_sales_return_delivery_status
  CHECK (return_delivery_status IS NULL OR return_delivery_status IN ('AWAITING_PICKUP','IN_TRANSIT','DELIVERED_TO_SHOP','PICKUP_FAILED'));

ALTER TABLE after_sales_events
  MODIFY COLUMN actor_id BIGINT UNSIGNED NULL,
  ADD COLUMN IF NOT EXISTS actor_name_override VARCHAR(160) NULL;
