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
