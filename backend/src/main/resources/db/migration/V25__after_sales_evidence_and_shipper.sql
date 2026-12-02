-- V25: Customer evidence images (1-5 photos) and two-way carrier webhook tracking for exchanges & returns.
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

UPDATE exchange_requests
SET return_delivery_status = CASE
      WHEN status IN ('SHIPPING','DELIVERY_FAILED','COMPLETED') THEN 'DELIVERED_TO_SHOP'
      ELSE 'IN_TRANSIT'
    END,
    updated_at = updated_at
WHERE return_tracking_code IS NOT NULL AND return_delivery_status IS NULL;

UPDATE exchange_requests
SET outbound_delivery_status = CASE status
      WHEN 'COMPLETED' THEN 'DELIVERED'
      WHEN 'DELIVERY_FAILED' THEN 'RETURNED_TO_SHOP'
      ELSE 'IN_TRANSIT'
    END,
    updated_at = updated_at
WHERE outbound_tracking_code IS NOT NULL AND outbound_delivery_status IS NULL;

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

UPDATE after_sales_requests
SET return_delivery_status = CASE
      WHEN status = 'COMPLETED' THEN 'DELIVERED_TO_SHOP'
      ELSE 'IN_TRANSIT'
    END,
    updated_at = updated_at
WHERE return_tracking_code IS NOT NULL AND return_delivery_status IS NULL;

ALTER TABLE after_sales_events
  MODIFY COLUMN actor_id BIGINT UNSIGNED NULL,
  ADD COLUMN IF NOT EXISTS actor_name_override VARCHAR(160) NULL;
