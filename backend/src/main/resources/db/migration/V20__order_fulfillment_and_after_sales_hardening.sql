ALTER TABLE users
    ADD COLUMN IF NOT EXISTS refund_bank_name VARCHAR(160) NULL,
    ADD COLUMN IF NOT EXISTS refund_account_number VARCHAR(40) NULL,
    ADD COLUMN IF NOT EXISTS refund_account_holder VARCHAR(160) NULL;

ALTER TABLE orders
    ADD COLUMN IF NOT EXISTS shipping_carrier VARCHAR(80) NULL,
    ADD COLUMN IF NOT EXISTS tracking_code VARCHAR(80) NULL;

ALTER TABLE after_sales_requests
    ADD COLUMN IF NOT EXISTS return_carrier VARCHAR(80) NULL,
    ADD COLUMN IF NOT EXISTS return_tracking_code VARCHAR(80) NULL,
    ADD COLUMN IF NOT EXISTS return_shipped_at DATETIME(6) NULL;

ALTER TABLE exchange_requests
    ADD COLUMN IF NOT EXISTS return_carrier VARCHAR(80) NULL,
    ADD COLUMN IF NOT EXISTS return_tracking_code VARCHAR(80) NULL,
    ADD COLUMN IF NOT EXISTS return_shipped_at DATETIME(6) NULL,
    ADD COLUMN IF NOT EXISTS outbound_carrier VARCHAR(80) NULL,
    ADD COLUMN IF NOT EXISTS outbound_tracking_code VARCHAR(80) NULL;
