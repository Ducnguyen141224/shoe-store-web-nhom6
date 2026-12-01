ALTER TABLE after_sales_requests
    ADD COLUMN IF NOT EXISTS refund_bank_name VARCHAR(160) NULL,
    ADD COLUMN IF NOT EXISTS refund_account_number VARCHAR(40) NULL,
    ADD COLUMN IF NOT EXISTS refund_account_holder VARCHAR(160) NULL;
