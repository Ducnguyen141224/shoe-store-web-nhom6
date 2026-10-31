-- Only explicit product interactions. No chat content, email, IP or keystrokes.
CREATE TABLE IF NOT EXISTS user_interaction_events (
    id CHAR(36) NOT NULL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    event_type VARCHAR(32) NOT NULL,
    product_id BIGINT NOT NULL,
    occurred_at DATETIME(6) NOT NULL,
    INDEX idx_interaction_time_type (occurred_at, event_type),
    INDEX idx_interaction_user_time (user_id, occurred_at),
    INDEX idx_interaction_product (product_id, event_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
