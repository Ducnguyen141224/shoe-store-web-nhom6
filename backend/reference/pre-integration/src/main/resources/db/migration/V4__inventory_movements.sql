CREATE TABLE inventory_movements (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    variant_id BIGINT NOT NULL REFERENCES product_variants(id),
    order_id BIGINT REFERENCES orders(id),
    delta INT NOT NULL,
    reason VARCHAR(40) NOT NULL,
    operation_key VARCHAR(100) NOT NULL UNIQUE,
    occurred_at DATETIME2 NOT NULL
);
CREATE INDEX ix_inventory_movement_variant ON inventory_movements(variant_id, id);
