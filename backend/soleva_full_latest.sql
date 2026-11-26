-- SOLEVA FULL DATABASE - schema V1 through V9
-- Import once into MariaDB 10.6+ (MariaDB 11.7+ required when AI vector storage is enabled).
-- This file creates and selects the database named soleva.


-- ===== BEGIN backend\soleva_mariadb.sql =====
-- SOLEVA / MariaDB 10.6+ bootstrap schema and demonstration catalog.
-- Run once against an EMPTY schema. From the repository root in the MariaDB
-- command-line client, use: SOURCE backend/soleva_mariadb.sql;
-- This script creates the database but does not create a DB account or store credentials.
-- Do not import into a database that already has SOLEVA tables: CREATE TABLE will stop on a collision.
-- Dates/times are UTC DATETIME(6); application connections must also use UTC.
-- Amounts are VND in DECIMAL(19,0). API should serialize monetary values as strings.
-- Java/JPA mappings and Flyway baseline must follow this schema before enabling ddl-auto=validate/Flyway.
-- The cart and selected coupon remain in HttpSession; there is intentionally no carts table.
-- Business rules (authorization, state transitions, stock locking, totals, coupon limits)
-- must be checked in transactional services. CHECK/FK/UNIQUE protect database integrity.
-- To delete an unsold product, the service first deletes its variants; order_items
-- block deletion of sold variants. A category with any product remains protected.

SET NAMES utf8mb4;
SET time_zone = '+00:00';
CREATE DATABASE IF NOT EXISTS soleva CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE soleva;

CREATE TABLE roles (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code VARCHAR(32) NOT NULL,
  name VARCHAR(100) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_roles_code (code)
) ENGINE=InnoDB;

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
) ENGINE=InnoDB;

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
) ENGINE=InnoDB;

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
) ENGINE=InnoDB;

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
) ENGINE=InnoDB;

CREATE TABLE categories (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code VARCHAR(40) NOT NULL,
  slug VARCHAR(140) NOT NULL,
  name VARCHAR(140) NOT NULL,
  description VARCHAR(500) NULL,
  active TINYINT(1) NOT NULL DEFAULT 1,
  display_order INT NOT NULL DEFAULT 0,
  version BIGINT UNSIGNED NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_categories_code (code),
  UNIQUE KEY uq_categories_slug (slug),
  KEY ix_categories_active_order (active, display_order)
) ENGINE=InnoDB;

CREATE TABLE colors (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code VARCHAR(40) NOT NULL,
  name VARCHAR(80) NOT NULL,
  hex_value CHAR(7) CHARACTER SET ascii NOT NULL,
  active TINYINT(1) NOT NULL DEFAULT 1,
  PRIMARY KEY (id),
  UNIQUE KEY uq_colors_code (code),
  CONSTRAINT ck_colors_hex CHECK (hex_value REGEXP '^#[0-9A-Fa-f]{6}$')
) ENGINE=InnoDB;

CREATE TABLE sizes (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code VARCHAR(30) NOT NULL,
  label VARCHAR(30) NOT NULL,
  size_system VARCHAR(20) NOT NULL DEFAULT 'EU',
  sort_order DECIMAL(6,2) NOT NULL,
  active TINYINT(1) NOT NULL DEFAULT 1,
  PRIMARY KEY (id),
  UNIQUE KEY uq_sizes_code (code),
  UNIQUE KEY uq_sizes_system_label (size_system, label)
) ENGINE=InnoDB;

CREATE TABLE products (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  category_id BIGINT UNSIGNED NOT NULL,
  code VARCHAR(60) NOT NULL,
  slug VARCHAR(180) NOT NULL,
  name VARCHAR(180) NOT NULL,
  short_description VARCHAR(500) NULL,
  description TEXT NULL,
  material VARCHAR(500) NULL,
  gender VARCHAR(16) NOT NULL DEFAULT 'UNISEX',
  price DECIMAL(19,0) NOT NULL,
  compare_at_price DECIMAL(19,0) NULL,
  lifecycle_status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
  is_demo TINYINT(1) NOT NULL DEFAULT 0,
  published_at DATETIME(6) NULL,
  version BIGINT UNSIGNED NOT NULL DEFAULT 0,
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
) ENGINE=InnoDB;

CREATE TABLE product_variants (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  product_id BIGINT UNSIGNED NOT NULL,
  color_id BIGINT UNSIGNED NOT NULL,
  size_id BIGINT UNSIGNED NOT NULL,
  sku VARCHAR(100) NOT NULL,
  stock_quantity INT NOT NULL DEFAULT 0,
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
) ENGINE=InnoDB;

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
) ENGINE=InnoDB;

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
) ENGINE=InnoDB;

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
  CONSTRAINT ck_inventory_reason CHECK (reason IN ('INITIAL','ADJUSTMENT','ORDER_PLACED','ORDER_ITEM_EDIT','ORDER_CANCELLED'))
) ENGINE=InnoDB;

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
) ENGINE=InnoDB;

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
  CONSTRAINT ck_payments_status CHECK (status IN ('UNPAID','PAID','REFUND_PENDING','REFUNDED','CANCELLED')),
  CONSTRAINT ck_payments_amount CHECK (amount >= 0)
) ENGINE=InnoDB;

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
) ENGINE=InnoDB;

CREATE TABLE refunds (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  payment_id BIGINT UNSIGNED NOT NULL,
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
) ENGINE=InnoDB;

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
) ENGINE=InnoDB;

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
) ENGINE=InnoDB;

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
) ENGINE=InnoDB;

CREATE TABLE newsletter_subscriptions (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  email VARCHAR(254) NOT NULL,
  normalized_email VARCHAR(254) NOT NULL,
  status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
  consent_source VARCHAR(100) NOT NULL,
  consent_at DATETIME(6) NULL,
  confirm_token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
  unsubscribe_token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_newsletter_email (normalized_email),
  UNIQUE KEY uq_newsletter_confirm_token (confirm_token_hash),
  UNIQUE KEY uq_newsletter_unsubscribe_token (unsubscribe_token_hash),
  CONSTRAINT ck_newsletter_status CHECK (status IN ('PENDING','ACTIVE','UNSUBSCRIBED'))
) ENGINE=InnoDB;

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
) ENGINE=InnoDB;

CREATE TABLE content_pages (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  slug VARCHAR(180) NOT NULL,
  title VARCHAR(180) NOT NULL,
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
) ENGINE=InnoDB;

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
) ENGINE=InnoDB;

-- Seed below is DEMO data only. It has no customer identities, passwords, orders,
-- fabricated reviews, or live payment credentials.
-- Product photos are the existing local four-cell sheet at
-- frontend/public/images/product-sheet.png. LOCAL_SPRITE + sprite_index 0..3
-- matches ProductMedia's current imageIndex/backgroundPosition behavior.
-- The API must expose a usable image URL plus media_kind/sprite_index; clients
-- must not render the whole sheet as a single ordinary <img>.

INSERT INTO roles (id, code, name) VALUES
  (1, 'CUSTOMER', 'Khách hàng'),
  (2, 'ADMIN', 'Quản trị viên');

INSERT INTO categories (id, code, slug, name, description, active, display_order) VALUES
  (1, 'RUNNING', 'giay-chay-bo', 'Giày chạy bộ', 'Giày cho vận động và chạy hằng ngày.', 1, 1),
  (2, 'SPORT', 'giay-the-thao', 'Giày thể thao', 'Giày thể thao linh hoạt cho nhịp sống đô thị.', 1, 2),
  (3, 'FASHION', 'giay-thoi-trang', 'Giày thời trang', 'Các mẫu giày dễ phối trong nhiều hoàn cảnh.', 1, 3),
  (4, 'SANDAL', 'sandal-va-dep', 'Sandal và dép', 'Danh mục dự kiến, chưa có sản phẩm demo.', 0, 4);

INSERT INTO colors (id, code, name, hex_value) VALUES
  (1, 'WHITE', 'Trắng', '#F7F7F5'),
  (2, 'BLACK', 'Đen', '#17181A'),
  (3, 'GRAY', 'Xám', '#777D86'),
  (4, 'SILVER', 'Bạc', '#BFC4CC'),
  (5, 'CREAM', 'Kem', '#E7E2D6'),
  (6, 'COBALT', 'Cobalt', '#1746E0');

INSERT INTO sizes (id, code, label, size_system, sort_order) VALUES
  (1, 'EU-36', '36', 'EU', 36), (2, 'EU-37', '37', 'EU', 37),
  (3, 'EU-38', '38', 'EU', 38), (4, 'EU-39', '39', 'EU', 39),
  (5, 'EU-40', '40', 'EU', 40), (6, 'EU-41', '41', 'EU', 41),
  (7, 'EU-42', '42', 'EU', 42), (8, 'EU-43', '43', 'EU', 43),
  (9, 'EU-44', '44', 'EU', 44);

-- Names, prices and descriptions follow frontend/src/data/products.ts.
-- They remain demonstration products; no claim is made that these are real
-- inventory or photographed variants. Image assets already ship with the UI.
INSERT INTO products
  (id, category_id, code, slug, name, short_description, material, gender,
   price, compare_at_price, lifecycle_status, is_demo, published_at)
VALUES
  (1, 1, 'SVL-001', 'vector-run-01', 'Vector Run 01',
   'Đệm êm và thân giày thoáng khí cho nhịp chạy hằng ngày.',
   'Mesh kỹ thuật, EVA và cao su', 'UNISEX', 1490000, 1690000, 'ACTIVE', 1, '2026-10-01 00:00:00'),
  (2, 2, 'SVL-002', 'sector-trail-02', 'Sector Trail 02',
   'Đế bám đa hướng và phom chunky chắc chắn cho đường phố.',
   'Mesh, suede tổng hợp và cao su gai', 'MALE', 1790000, NULL, 'ACTIVE', 1, '2026-08-01 00:00:00'),
  (3, 1, 'SVL-003', 'aero-mesh-03', 'Aero Mesh 03',
   'Cấu trúc mesh nhẹ, linh hoạt và phản hồi nhanh khi tăng tốc.',
   'Mesh thoáng khí và foam phản hồi', 'FEMALE', 1590000, NULL, 'ACTIVE', 1, '2026-10-01 00:00:00'),
  (4, 3, 'SVL-004', 'court-form-04', 'Court Form 04',
   'Phom court tối giản với tỷ lệ đế dày vừa phải, dễ phối đồ.',
   'Da tổng hợp và cao su cupsole', 'UNISEX', 1390000, NULL, 'ACTIVE', 1, '2026-08-01 00:00:00'),
  (5, 1, 'SVL-005', 'velocity-grid', 'Velocity Grid',
   'Đệm kép cho các buổi chạy tempo và quãng đường dài.',
   'Jacquard mesh, TPU và foam kép', 'MALE', 1890000, 2190000, 'ACTIVE', 1, '2026-08-01 00:00:00'),
  (6, 3, 'SVL-006', 'metro-chunk', 'Metro Chunk',
   'Khối đế mạnh, thân giày ôm gọn cho phong cách city utility.',
   'Mesh, nubuck tổng hợp và EVA', 'FEMALE', 1690000, NULL, 'ACTIVE', 1, '2026-08-01 00:00:00'),
  (7, 2, 'SVL-007', 'studio-silver', 'Studio Silver',
   'Bề mặt ánh bạc tinh tế, cân bằng giữa hiệu năng và thời trang.',
   'Mesh ánh kim và cao su nhẹ', 'FEMALE', 1750000, NULL, 'ACTIVE', 1, '2026-10-01 00:00:00'),
  (8, 3, 'SVL-008', 'everyday-court', 'Everyday Court',
   'Đôi giày court gọn gàng cho lịch trình hằng ngày.',
   'Da tổng hợp mềm và cao su', 'MALE', 1290000, 1490000, 'ACTIVE', 1, '2026-08-01 00:00:00'),
  (9, 1, 'SVL-009', 'pace-control', 'Pace Control',
   'Đế rocker chuyển bước mượt và ổn định trong nhịp chạy dài.',
   'Engineered mesh và foam rocker', 'UNISEX', 1990000, NULL, 'ACTIVE', 1, '2026-08-01 00:00:00'),
  (10, 2, 'SVL-010', 'night-shift', 'Night Shift',
   'Phom trail thành thị với độ bám tốt trong nhiều điều kiện.',
   'Ripstop, mesh và cao su carbon', 'MALE', 1650000, NULL, 'ACTIVE', 1, '2026-08-01 00:00:00'),
  (11, 1, 'SVL-011', 'silver-relay', 'Silver Relay',
   'Tỷ trọng nhẹ và thân giày mềm cho chuyển động linh hoạt.',
   'Open mesh và foam mật độ thấp', 'FEMALE', 1850000, NULL, 'ACTIVE', 1, '2026-10-01 00:00:00'),
  (12, 3, 'SVL-012', 'low-form-mono', 'Low Form Mono',
   'Tỷ lệ tối giản, bề mặt sạch và độ êm vừa đủ cho cả ngày.',
   'Da tổng hợp và đế cao su đúc', 'UNISEX', 1450000, NULL, 'ACTIVE', 1, '2026-08-01 00:00:00');

UPDATE products SET description = short_description WHERE is_demo = 1;

-- ProductMedia currently uses one four-cell image sheet. A standalone image
-- URL can replace a LOCAL_SPRITE row when real, licensed product photos exist.
INSERT INTO product_images
  (product_id, storage_key, media_kind, sprite_index, alt_text, position, is_primary)
VALUES
  (1, '/images/product-sheet.png', 'LOCAL_SPRITE', 0, 'Vector Run 01 - ảnh minh họa', 0, 1),
  (2, '/images/product-sheet.png', 'LOCAL_SPRITE', 1, 'Sector Trail 02 - ảnh minh họa', 0, 1),
  (3, '/images/product-sheet.png', 'LOCAL_SPRITE', 2, 'Aero Mesh 03 - ảnh minh họa', 0, 1),
  (4, '/images/product-sheet.png', 'LOCAL_SPRITE', 3, 'Court Form 04 - ảnh minh họa', 0, 1),
  (5, '/images/product-sheet.png', 'LOCAL_SPRITE', 0, 'Velocity Grid - ảnh minh họa', 0, 1),
  (6, '/images/product-sheet.png', 'LOCAL_SPRITE', 1, 'Metro Chunk - ảnh minh họa', 0, 1),
  (7, '/images/product-sheet.png', 'LOCAL_SPRITE', 2, 'Studio Silver - ảnh minh họa', 0, 1),
  (8, '/images/product-sheet.png', 'LOCAL_SPRITE', 3, 'Everyday Court - ảnh minh họa', 0, 1),
  (9, '/images/product-sheet.png', 'LOCAL_SPRITE', 0, 'Pace Control - ảnh minh họa', 0, 1),
  (10, '/images/product-sheet.png', 'LOCAL_SPRITE', 1, 'Night Shift - ảnh minh họa', 0, 1),
  (11, '/images/product-sheet.png', 'LOCAL_SPRITE', 2, 'Silver Relay - ảnh minh họa', 0, 1),
  (12, '/images/product-sheet.png', 'LOCAL_SPRITE', 3, 'Low Form Mono - ảnh minh họa', 0, 1);

-- Temporary import plan only; it is not part of the application schema.
-- Each product has two normalized colors. Stock is distributed across
-- available color-size combinations and sums to the frontend mock's total.
CREATE TEMPORARY TABLE demo_variant_plan (
  product_id BIGINT UNSIGNED NOT NULL,
  color_id BIGINT UNSIGNED NOT NULL,
  color_suffix VARCHAR(4) NOT NULL,
  color_rank TINYINT NOT NULL,
  total_stock INT NOT NULL,
  unavailable_sizes VARCHAR(40) NOT NULL,
  unavailable_count TINYINT NOT NULL
);

INSERT INTO demo_variant_plan VALUES
  (1, 6, 'CB', 1, 27, '36,44', 2), (1, 1, 'WH', 2, 27, '36,44', 2),
  (2, 2, 'BK', 1, 18, '37,38', 2), (2, 3, 'GY', 2, 18, '37,38', 2),
  (3, 4, 'SL', 1, 34, '42,43,44', 3), (3, 3, 'GY', 2, 34, '42,43,44', 3),
  (4, 5, 'CR', 1, 22, '36,41', 2), (4, 1, 'WH', 2, 22, '36,41', 2),
  (5, 6, 'CB', 1, 15, '39', 1), (5, 2, 'BK', 2, 15, '39', 1),
  (6, 2, 'BK', 1, 29, '43,44', 2), (6, 3, 'GY', 2, 29, '43,44', 2),
  (7, 4, 'SL', 1, 12, '36,37', 2), (7, 1, 'WH', 2, 12, '36,37', 2),
  (8, 5, 'CR', 1, 41, '40', 1), (8, 1, 'WH', 2, 41, '40', 1),
  (9, 6, 'CB', 1, 19, '36,42', 2), (9, 3, 'GY', 2, 19, '36,42', 2),
  (10, 2, 'BK', 1, 24, '38,44', 2), (10, 6, 'CB', 2, 24, '38,44', 2),
  (11, 4, 'SL', 1, 17, '41,44', 2), (11, 3, 'GY', 2, 17, '41,44', 2),
  (12, 5, 'CR', 1, 31, '37', 1), (12, 2, 'BK', 2, 31, '37', 1);

INSERT INTO product_variants
  (product_id, color_id, size_id, sku, stock_quantity, active)
SELECT d.product_id, d.color_id, d.size_id, d.sku,
       CASE WHEN d.unavailable = 1 THEN 0
            ELSE FLOOR(d.total_stock / d.available_count)
               + CASE WHEN d.available_rank <= MOD(d.total_stock, d.available_count) THEN 1 ELSE 0 END
       END, 1
FROM (
  SELECT p.product_id, p.color_id, s.id AS size_id,
         CONCAT(pr.code, '-', p.color_suffix, '-', s.label) AS sku,
         p.total_stock,
         2 * (9 - p.unavailable_count) AS available_count,
         CASE WHEN FIND_IN_SET(s.label, p.unavailable_sizes) > 0 THEN 1 ELSE 0 END AS unavailable,
         ROW_NUMBER() OVER (
           PARTITION BY p.product_id
           ORDER BY CASE WHEN FIND_IN_SET(s.label, p.unavailable_sizes) > 0 THEN 1 ELSE 0 END,
                    p.color_rank, s.sort_order
         ) AS available_rank
  FROM demo_variant_plan p
  JOIN products pr ON pr.id = p.product_id
  CROSS JOIN sizes s
  WHERE s.size_system = 'EU'
) d;

DROP TEMPORARY TABLE demo_variant_plan;

INSERT INTO inventory_movements
  (variant_id, order_id, delta_quantity, reason, operation_key, actor_id)
SELECT id, NULL, stock_quantity, 'INITIAL', CONCAT('DEMO-INITIAL-', sku), NULL
FROM product_variants
WHERE stock_quantity > 0;

-- Disabled example coupon based on the cart UI. An admin may activate it
-- after confirming terms. No fake users, orders, payments or reviews are seeded.
INSERT INTO coupons
  (code, discount_type, discount_value, minimum_subtotal, max_per_customer, active)
VALUES ('SOLEVA10', 'PERCENT', 10, 0, 1, 0);

-- Expected checks after import:
-- SELECT COUNT(*) AS product_count FROM products;           -- 12
-- SELECT COUNT(*) AS variant_count FROM product_variants;   -- 216
-- SELECT p.code, SUM(v.stock_quantity) AS stock
-- FROM products p JOIN product_variants v ON v.product_id = p.id
-- GROUP BY p.id, p.code ORDER BY p.id;
-- Dashboard counts/revenue must come from actual orders, not UI mock numbers.

-- ===== END backend\soleva_mariadb.sql =====

-- ===== BEGIN backend\src\main\resources\db\migration\V2__case_sensitive_order_request_keys.sql =====
-- Idempotency keys are opaque ASCII identifiers, not natural-language text.
ALTER TABLE order_requests
    MODIFY idempotency_key VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL;

-- ===== END backend\src\main\resources\db\migration\V2__case_sensitive_order_request_keys.sql =====

-- ===== BEGIN backend\src\main\resources\db\migration\V3__integrate_team_modules.sql =====
-- Additive integration for the shared MariaDB bootstrap. No customer data is deleted.
ALTER TABLE products ADD COLUMN IF NOT EXISTS catalog_revision BIGINT NOT NULL DEFAULT 0;
ALTER TABLE product_variants ADD COLUMN IF NOT EXISTS stock_initialized BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE colors ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE sizes ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE product_images
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS content_type VARCHAR(100) NOT NULL DEFAULT 'image/webp',
    ADD COLUMN IF NOT EXISTS byte_size BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS width INT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS height INT NOT NULL DEFAULT 0;
ALTER TABLE newsletter_subscriptions
    ADD COLUMN IF NOT EXISTS confirm_expires_at DATETIME(6) NULL,
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

-- ===== END backend\src\main\resources\db\migration\V3__integrate_team_modules.sql =====

-- ===== BEGIN backend\src\main\resources\db\migration\V4__content_page_drafts.sql =====
-- Khởi tạo khung trang; nhóm tự biên tập và công bố nội dung đúng chính sách.
INSERT IGNORE INTO content_pages(slug,title,body,published) VALUES
('about','Giới thiệu SOLEVA','Nhóm bổ sung thông tin giới thiệu cửa hàng trước khi công bố.',0),
('size-guide','Hướng dẫn chọn size','Nhóm bổ sung bảng kích cỡ theo sản phẩm trước khi công bố.',0),
('shipping','Chính sách giao hàng','Nhóm xác nhận phạm vi giao hàng, phí và thời gian dự kiến trước khi công bố.',0),
('returns','Chính sách đổi trả','Nhóm xác nhận điều kiện, thời hạn và quy trình đổi trả trước khi công bố.',0),
('privacy','Chính sách bảo mật','Nhóm xác nhận cách xử lý thông tin khách hàng trước khi công bố.',0),
('terms','Điều khoản mua hàng','Nhóm xác nhận điều khoản mua hàng trước khi công bố.',0);

-- ===== END backend\src\main\resources\db\migration\V4__content_page_drafts.sql =====

-- ===== BEGIN backend\src\main\resources\db\migration\V5__align_catalog_contracts.sql =====
-- Mở rộng kích thước theo DTO; DRAFT được phép thiếu giới tính/giá.
-- validatePublish vẫn bắt buộc dữ liệu đầy đủ trước khi ACTIVE.
ALTER TABLE categories
    MODIFY code VARCHAR(64) NOT NULL,
    MODIFY slug VARCHAR(180) NOT NULL,
    MODIFY name VARCHAR(160) NOT NULL,
    MODIFY description VARCHAR(2000) NULL;
ALTER TABLE sizes MODIFY code VARCHAR(32) NOT NULL, MODIFY label VARCHAR(32) NOT NULL;
ALTER TABLE products
    MODIFY code VARCHAR(64) NOT NULL,
    MODIFY name VARCHAR(200) NOT NULL,
    MODIFY material VARCHAR(1000) NULL,
    MODIFY gender VARCHAR(16) NULL DEFAULT 'UNISEX',
    MODIFY price DECIMAL(19,0) NULL;
ALTER TABLE content_pages MODIFY title VARCHAR(200) NOT NULL;

-- ===== END backend\src\main\resources\db\migration\V5__align_catalog_contracts.sql =====

-- ===== BEGIN backend\src\main\resources\db\migration\V6__user_interaction_events.sql =====
-- Only explicit product interactions. No chat content, email, IP or keystrokes.
CREATE TABLE IF NOT EXISTS user_interaction_events (
    id CHAR(36) NOT NULL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    event_type VARCHAR(32) NOT NULL,
    product_id BIGINT NOT NULL,
    occurred_at DATETIME(6) NOT NULL,
    INDEX idx_interaction_time_type (occurred_at, event_type),
    INDEX idx_interaction_user_time (user_id, occurred_at),
    INDEX idx_interaction_product (product_id, event_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ===== END backend\src\main\resources\db\migration\V6__user_interaction_events.sql =====

-- ===== BEGIN backend\src\main\resources\db\migration\V7__assistant_memory_and_order_drafts.sql =====
-- Private conversation memory and immutable, owner-bound checkout drafts.
-- Run this file manually when Flyway is disabled for an existing database.
CREATE TABLE IF NOT EXISTS assistant_conversations (
    user_id BIGINT NOT NULL PRIMARY KEY,
    revision BIGINT NOT NULL DEFAULT 0,
    state_json LONGTEXT NOT NULL CHECK (JSON_VALID(state_json)),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS assistant_order_drafts (
    id CHAR(36) NOT NULL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    selection_id CHAR(36) NOT NULL,
    payload_json LONGTEXT NOT NULL CHECK (JSON_VALID(payload_json)),
    order_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_assistant_draft_owner (user_id, selection_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ===== END backend\src\main\resources\db\migration\V7__assistant_memory_and_order_drafts.sql =====

-- ===== BEGIN backend\src\main\resources\db\migration\V8__assistant_catalog_sync_jobs.sql =====
-- Durable, coalesced work queue: one row per product, including deleted products.
-- No FK: deletion still needs a job to remove the old vector.
CREATE TABLE IF NOT EXISTS assistant_catalog_sync_jobs (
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

-- ===== END backend\src\main\resources\db\migration\V8__assistant_catalog_sync_jobs.sql =====

-- ===== BEGIN V9__product_promotions.sql =====
CREATE TABLE IF NOT EXISTS promotions (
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
CREATE TABLE IF NOT EXISTS promotion_products (
    promotion_id BIGINT NOT NULL,
    product_id BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (promotion_id, product_id),
    INDEX idx_promotion_product (product_id),
    CONSTRAINT fk_promotion_campaign FOREIGN KEY (promotion_id) REFERENCES promotions(id) ON DELETE CASCADE,
    CONSTRAINT fk_promotion_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
-- ===== END V9__product_promotions.sql =====
