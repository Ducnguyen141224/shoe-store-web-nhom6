-- Additive upgrade: reserve window on approved exchanges.
ALTER TABLE exchange_requests
  ADD COLUMN IF NOT EXISTS reserve_expires_at DATETIME(6) NULL AFTER restock_returned;

ALTER TABLE exchange_requests
  ADD INDEX IF NOT EXISTS ix_exchange_approved_expiry (status, reserve_expires_at);
