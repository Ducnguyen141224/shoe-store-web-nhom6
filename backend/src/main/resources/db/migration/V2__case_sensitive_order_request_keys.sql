-- Idempotency keys are opaque ASCII identifiers, not natural-language text.
ALTER TABLE order_requests
    MODIFY idempotency_key VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL;
