-- Explicit local demo fixtures only; never run in the sqlserver profile.
INSERT INTO products(slug, name, price, image_url, active, version)
VALUES ('vector-run-01', N'Vector Run 01', 1490000, NULL, 1, 0);
INSERT INTO product_variants(product_id, sku, color, size_label, stock_quantity, active, version)
SELECT id, 'VECTOR-WHITE-40', N'Trắng', '40', 10, 1, 0 FROM products WHERE slug='vector-run-01';
INSERT INTO product_variants(product_id, sku, color, size_label, stock_quantity, active, version)
SELECT id, 'VECTOR-WHITE-41', N'Trắng', '41', 0, 1, 0 FROM products WHERE slug='vector-run-01';
INSERT INTO products(slug, name, price, image_url, active, version)
VALUES ('court-form-04', N'Court Form 04', 1390000, NULL, 1, 0);
INSERT INTO product_variants(product_id, sku, color, size_label, stock_quantity, active, version)
SELECT id, 'COURT-CREAM-39', N'Trắng ngà', '39', 5, 1, 0 FROM products WHERE slug='court-form-04';
INSERT INTO coupons(code, discount_type, discount_value, maximum_discount, minimum_subtotal,
    starts_at, expires_at, usage_limit, per_user_limit, used_count, active, version)
VALUES ('SOLEVA10', 'PERCENT', 10, 200000, 500000,
    '2026-01-01T00:00:00', '2030-01-01T00:00:00', 100, 1, 0, 1, 0);
