-- Additive upgrade for existing installations. No catalog/account/order rows are replaced.
INSERT INTO roles(code,name) SELECT 'STAFF','Nhân viên xử lý đơn và đổi hàng'
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE code='STAFF');

ALTER TABLE inventory_movements DROP CONSTRAINT IF EXISTS ck_inventory_reason;
ALTER TABLE inventory_movements ADD CONSTRAINT ck_inventory_reason CHECK
  (reason IN ('INITIAL','ADJUSTMENT','ORDER_PLACED','ORDER_ITEM_EDIT','ORDER_CANCELLED','EXCHANGE_OUT','EXCHANGE_RETURN'));

CREATE TABLE IF NOT EXISTS exchange_requests (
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
  version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  UNIQUE KEY uq_exchange_request_key (user_id,request_key),
  KEY ix_exchange_user (user_id,created_at),
  KEY ix_exchange_status (status,created_at),
  KEY ix_exchange_item (order_item_id,status),
  CONSTRAINT fk_exchange_user FOREIGN KEY(user_id) REFERENCES users(id),
  CONSTRAINT fk_exchange_order FOREIGN KEY(order_id) REFERENCES orders(id),
  CONSTRAINT fk_exchange_item FOREIGN KEY(order_item_id) REFERENCES order_items(id),
  CONSTRAINT fk_exchange_variant FOREIGN KEY(replacement_variant_id) REFERENCES product_variants(id),
  CONSTRAINT fk_exchange_operator FOREIGN KEY(processed_by) REFERENCES users(id),
  CONSTRAINT ck_exchange_quantity CHECK(quantity BETWEEN 1 AND 999),
  CONSTRAINT ck_exchange_status CHECK(status IN ('REQUESTED','APPROVED','REJECTED','COMPLETED','CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS exchange_events (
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
