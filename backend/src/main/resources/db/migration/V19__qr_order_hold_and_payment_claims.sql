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
