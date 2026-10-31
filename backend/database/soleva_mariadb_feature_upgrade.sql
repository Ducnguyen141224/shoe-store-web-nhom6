USE soleva;

CREATE TABLE IF NOT EXISTS user_interaction_events (
    id CHAR(36) NOT NULL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    event_type VARCHAR(32) NOT NULL,
    product_id BIGINT NOT NULL,
    occurred_at DATETIME(6) NOT NULL,

    INDEX idx_interaction_time_type (occurred_at, event_type),
    INDEX idx_interaction_user_time (user_id, occurred_at),
    INDEX idx_interaction_product (product_id, event_type)
    ) ENGINE=InnoDB
    DEFAULT CHARSET=utf8mb4
    COLLATE=utf8mb4_unicode_ci;

-- Luu hoi thoai va ket qua tim gan nhat theo tai khoan (migration V7).
CREATE TABLE IF NOT EXISTS assistant_conversations (
    user_id BIGINT NOT NULL PRIMARY KEY,
    revision BIGINT NOT NULL DEFAULT 0,
    state_json LONGTEXT NOT NULL CHECK (JSON_VALID(state_json)),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Luu ban nhap bao gia va don da tao de xac nhan an toan, tranh don trung.
CREATE TABLE IF NOT EXISTS assistant_order_drafts (
    id CHAR(36) NOT NULL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    selection_id CHAR(36) NOT NULL,
    payload_json LONGTEXT NOT NULL CHECK (JSON_VALID(payload_json)),
    order_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_assistant_draft_owner (user_id, selection_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Hang doi dong bo catalog AI (V8): mot dong moi san pham, giu tac vu qua lan khoi dong.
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
