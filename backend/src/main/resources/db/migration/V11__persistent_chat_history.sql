ALTER TABLE assistant_conversations ADD COLUMN IF NOT EXISTS conversation_id CHAR(36) NULL;
ALTER TABLE assistant_conversations ADD COLUMN IF NOT EXISTS deleted BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE assistant_conversations SET conversation_id=UUID() WHERE conversation_id IS NULL;
ALTER TABLE assistant_conversations MODIFY conversation_id CHAR(36) NOT NULL;
ALTER TABLE assistant_conversations DROP PRIMARY KEY, ADD PRIMARY KEY(user_id,conversation_id);

CREATE TABLE IF NOT EXISTS assistant_chat_accounts (
    user_id BIGINT NOT NULL PRIMARY KEY,
    conversation_id CHAR(36) NOT NULL,
    revision BIGINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
INSERT IGNORE INTO assistant_chat_accounts(user_id,conversation_id,revision)
SELECT user_id,conversation_id,revision FROM assistant_conversations;

CREATE TABLE IF NOT EXISTS assistant_history_outbox (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    conversation_id CHAR(36) NOT NULL,
    revision BIGINT NOT NULL,
    payload_json LONGTEXT NOT NULL CHECK(JSON_VALID(payload_json)),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    attempts INT NOT NULL DEFAULT 0,
    next_attempt_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    delivered_at DATETIME(6) NULL,
    INDEX ix_history_due(delivered_at,next_attempt_at,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Export the surviving legacy window once. Messages already removed by old versions cannot be recovered.
INSERT INTO assistant_history_outbox(user_id,conversation_id,revision,payload_json,created_at,next_attempt_at)
SELECT c.user_id,c.conversation_id,c.revision,c.state_json,c.updated_at,UTC_TIMESTAMP(6)
FROM assistant_conversations c
WHERE NOT EXISTS (SELECT 1 FROM assistant_history_outbox o WHERE o.conversation_id=c.conversation_id);
