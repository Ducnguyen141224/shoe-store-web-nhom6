CREATE TABLE IF NOT EXISTS catalog_code_sequences (
    sequence_name VARCHAR(40) NOT NULL PRIMARY KEY,
    last_value BIGINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO catalog_code_sequences(sequence_name, last_value) VALUES ('product', 0)
ON DUPLICATE KEY UPDATE sequence_name=VALUES(sequence_name);
