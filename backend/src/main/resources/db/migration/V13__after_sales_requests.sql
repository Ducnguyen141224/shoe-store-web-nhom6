-- Additive upgrade: requests to cancel an order or return selected purchased units.
CREATE TABLE IF NOT EXISTS after_sales_requests (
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

CREATE TABLE IF NOT EXISTS after_sales_events (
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

ALTER TABLE inventory_movements DROP CONSTRAINT IF EXISTS ck_inventory_reason;
ALTER TABLE inventory_movements ADD CONSTRAINT ck_inventory_reason CHECK
 (reason IN ('INITIAL','ADJUSTMENT','ORDER_PLACED','ORDER_ITEM_EDIT','ORDER_CANCELLED','EXCHANGE_OUT','EXCHANGE_RETURN','RETURN_RECEIVED'));
ALTER TABLE payments DROP CONSTRAINT IF EXISTS ck_payments_status;
ALTER TABLE payments ADD CONSTRAINT ck_payments_status CHECK
 (status IN ('UNPAID','PAID','REFUND_PENDING','PARTIALLY_REFUNDED','REFUNDED','CANCELLED'));
