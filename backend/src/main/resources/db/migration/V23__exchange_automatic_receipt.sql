-- NULL actor means a system action, not a customer or administrator confirmation.
ALTER TABLE exchange_events MODIFY actor_id BIGINT UNSIGNED NULL;
ALTER TABLE exchange_requests
  ADD INDEX IF NOT EXISTS ix_exchange_shipping_receipt (status,outbound_shipped_at,id);
