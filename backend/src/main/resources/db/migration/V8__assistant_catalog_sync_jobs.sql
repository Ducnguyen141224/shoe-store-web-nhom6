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
