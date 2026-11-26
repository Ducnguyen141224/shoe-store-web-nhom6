-- SOLEVA / MariaDB 10.6+
-- File 2/2: Dữ liệu khởi tạo và dữ liệu cửa hàng mẫu đầy đủ (chạy SAU 01_soleva_schema.sql).
-- Cách chạy từ thư mục gốc repository (MariaDB CLI):
--   mariadb --default-character-set=utf8mb4 -u root -p < backend/database/02_soleva_data.sql
-- Hoặc trong HeidiSQL: mở toàn bộ file này trong Query tab mới và nhấn F9.
-- Lưu ý:
-- - Không chứa DDL tạo bảng (dùng 01_soleva_schema.sql trước).
-- - An toàn khi chạy lặp lại (idempotent): nếu đã seed đủ sẽ bỏ qua và giữ nguyên dữ liệu hiện có;
--   nếu phát hiện dữ liệu trùng không có dấu mốc hoàn tất sẽ dừng và rollback để tránh ghi đè.
-- - Mật khẩu mặc định của các tài khoản mẫu (admin@soleva.test, minh.anh@example.com, ...): Soleva@123 (BCrypt).
-- - Ảnh sản phẩm sử dụng sprite cục bộ /images/product-sheet.png (LOCAL_SPRITE, không chứa link ngoài).

SET NAMES utf8mb4;
SET time_zone = '+00:00';
USE soleva;

DROP PROCEDURE IF EXISTS soleva_seed_all;
DELIMITER ^^
CREATE PROCEDURE soleva_seed_all()
seed: BEGIN
    DECLARE seed_time DATETIME(6);
    DECLARE admin_id BIGINT UNSIGNED;
    DECLARE store_hash VARCHAR(255);
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        DROP TEMPORARY TABLE IF EXISTS
            demo_variant_plan,
            store_pages,
            store_people,
            store_product_details,
            store_categories,
            seed_store_lines,
            seed_store_orders,
            seed_store_products,
            seed_store_numbers;
        ROLLBACK;
        RESIGNAL;
    END;

    SET time_zone = '+00:00';
    START TRANSACTION;

    IF EXISTS (
        SELECT 1 FROM audit_logs
        WHERE action = 'STORE_SEED_COMPLETED'
          AND entity_type = 'STORE_SEED'
          AND entity_id = 'soleva-store-v2'
    ) THEN
        COMMIT;
        SELECT 'SOLEVA data already installed; existing data was preserved.' AS result;
        LEAVE seed;
    END IF;

    IF EXISTS (SELECT 1 FROM roles WHERE code IN ('CUSTOMER','ADMIN'))
       OR EXISTS (SELECT 1 FROM categories WHERE code IN ('RUNNING','SPORT','FASHION','SANDAL','SV-RUN','SV-SPORT','SV-CITY','SV-SANDAL','SV-ARCHIVE'))
       OR EXISTS (SELECT 1 FROM colors WHERE code IN ('WHITE','BLACK','GRAY','SILVER','CREAM','COBALT'))
       OR EXISTS (SELECT 1 FROM sizes WHERE code IN ('EU-36','EU-37','EU-38','EU-39','EU-40','EU-41','EU-42','EU-43','EU-44'))
       OR EXISTS (SELECT 1 FROM users WHERE normalized_email IN ('minh.anh@example.com','hoang.nam@example.com','thu.ha@example.com','gia.huy@example.com','ngoc.linh@example.com','tuan.kiet@example.com','thao.vy@example.com','quang.minh@example.com','bao.ngoc@example.com','duc.anh@example.com','khanh.chi@example.com','nhat.long@example.com','thanh.truc@example.com','quoc.bao@example.com','ha.my@example.com','anh.khoa@example.com','admin@soleva.test','staff@soleva.test'))
       OR EXISTS (SELECT 1 FROM products WHERE code BETWEEN 'SVL-001' AND 'SVL-012' OR code BETWEEN 'SV-101' AND 'SV-120' OR slug IN ('stride-daily','tempo-pro','breeze-runner','urban-court','peak-trail','flex-training','cloud-pace','classic-low','marathon-elite','canvas-weekend','court-motion','terrain-grip','coast-sandal','soft-slide','city-strap','mono-limited','prototype-runner','studio-concept','heritage-2025','retro-court'))
       OR EXISTS (SELECT 1 FROM coupons WHERE code IN ('SOLEVA10','WELCOME10','SAVE100K','SUMMER15','WEEKEND20','THANKYOU50','MEMBER100'))
       OR EXISTS (SELECT 1 FROM orders WHERE order_code BETWEEN 'SV-000001' AND 'SV-000060')
       OR EXISTS (SELECT 1 FROM newsletter_subscriptions WHERE normalized_email IN ('minh.anh@example.com','hoang.nam@example.com','thu.ha@example.com','gia.huy@example.com','ngoc.linh@example.com','tuan.kiet@example.com','thao.vy@example.com','quang.minh@example.com','bao.ngoc@example.com','duc.anh@example.com','khanh.chi@example.com','nhat.long@example.com','thanh.truc@example.com','quoc.bao@example.com','ha.my@example.com','anh.khoa@example.com','admin@soleva.test','staff@soleva.test'))
       OR EXISTS (SELECT 1 FROM registration_challenges WHERE normalized_email IN ('minh.anh@example.com','hoang.nam@example.com','thu.ha@example.com','gia.huy@example.com','ngoc.linh@example.com','tuan.kiet@example.com','thao.vy@example.com','quang.minh@example.com','bao.ngoc@example.com','duc.anh@example.com','khanh.chi@example.com','nhat.long@example.com','thanh.truc@example.com','quoc.bao@example.com','ha.my@example.com','anh.khoa@example.com','admin@soleva.test','staff@soleva.test')) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'SOLEVA target database already contains conflicting rows without completion marker. Nothing was imported.';
    END IF;

    -- ---------------------------------------------------------------------
    -- 1. Dữ liệu nền tảng: vai trò, danh mục gốc, màu sắc, kích cỡ
    -- ---------------------------------------------------------------------
    INSERT INTO roles (id, code, name) VALUES
      (1, 'CUSTOMER', 'Khách hàng'),
      (2, 'ADMIN', 'Quản trị viên');

    INSERT INTO categories (id, code, slug, name, description, active, display_order) VALUES
      (1, 'RUNNING', 'giay-chay-bo', 'Giày chạy bộ', 'Giày cho vận động và chạy hằng ngày.', 1, 1),
      (2, 'SPORT', 'giay-the-thao', 'Giày thể thao', 'Giày thể thao linh hoạt cho nhịp sống đô thị.', 1, 2),
      (3, 'FASHION', 'giay-thoi-trang', 'Giày thời trang', 'Các mẫu giày dễ phối trong nhiều hoàn cảnh.', 1, 3),
      (4, 'SANDAL', 'sandal-va-dep', 'Sandal và dép', 'Sandal và dép gọn nhẹ, phù hợp khi di chuyển hằng ngày.', 0, 4);

    INSERT INTO colors (id, code, name, hex_value) VALUES
      (1, 'WHITE', 'Trắng', '#F7F7F5'),
      (2, 'BLACK', 'Đen', '#17181A'),
      (3, 'GRAY', 'Xám', '#777D86'),
      (4, 'SILVER', 'Bạc', '#BFC4CC'),
      (5, 'CREAM', 'Kem', '#E7E2D6'),
      (6, 'COBALT', 'Cobalt', '#1746E0');

    INSERT INTO sizes (id, code, label, size_system, sort_order) VALUES
      (1, 'EU-36', '36', 'EU', 36), (2, 'EU-37', '37', 'EU', 37),
      (3, 'EU-38', '38', 'EU', 38), (4, 'EU-39', '39', 'EU', 39),
      (5, 'EU-40', '40', 'EU', 40), (6, 'EU-41', '41', 'EU', 41),
      (7, 'EU-42', '42', 'EU', 42), (8, 'EU-43', '43', 'EU', 43),
      (9, 'EU-44', '44', 'EU', 44);

    -- ---------------------------------------------------------------------
    -- 2. Bộ 12 sản phẩm nền tảng (SVL-001..SVL-012, 216 biến thể)
    -- ---------------------------------------------------------------------
    INSERT INTO products
      (id, category_id, code, slug, name, short_description, description, material, gender,
       price, compare_at_price, lifecycle_status, is_demo, published_at)
    VALUES
      (1, 1, 'SVL-001', 'vector-run-01', 'Vector Run 01',
       'Đệm êm và thân giày thoáng khí cho nhịp chạy hằng ngày.',
       'Đệm êm và thân giày thoáng khí cho nhịp chạy hằng ngày.',
       'Mesh kỹ thuật, EVA và cao su', 'UNISEX', 1490000, 1690000, 'ACTIVE', 0, '2026-10-01 00:00:00'),
      (2, 2, 'SVL-002', 'sector-trail-02', 'Sector Trail 02',
       'Đế bám đa hướng và phom chunky chắc chắn cho đường phố.',
       'Đế bám đa hướng và phom chunky chắc chắn cho đường phố.',
       'Mesh, suede tổng hợp và cao su gai', 'MALE', 1790000, NULL, 'ACTIVE', 0, '2026-08-01 00:00:00'),
      (3, 1, 'SVL-003', 'aero-mesh-03', 'Aero Mesh 03',
       'Cấu trúc mesh nhẹ, linh hoạt và phản hồi nhanh khi tăng tốc.',
       'Cấu trúc mesh nhẹ, linh hoạt và phản hồi nhanh khi tăng tốc.',
       'Mesh thoáng khí và foam phản hồi', 'FEMALE', 1590000, NULL, 'ACTIVE', 0, '2026-10-01 00:00:00'),
      (4, 3, 'SVL-004', 'court-form-04', 'Court Form 04',
       'Phom court tối giản với tỷ lệ đế dày vừa phải, dễ phối đồ.',
       'Phom court tối giản với tỷ lệ đế dày vừa phải, dễ phối đồ.',
       'Da tổng hợp và cao su cupsole', 'UNISEX', 1390000, NULL, 'ACTIVE', 0, '2026-08-01 00:00:00'),
      (5, 1, 'SVL-005', 'velocity-grid', 'Velocity Grid',
       'Đệm kép cho các buổi chạy tempo và quãng đường dài.',
       'Đệm kép cho các buổi chạy tempo và quãng đường dài.',
       'Jacquard mesh, TPU và foam kép', 'MALE', 1890000, 2190000, 'ACTIVE', 0, '2026-08-01 00:00:00'),
      (6, 3, 'SVL-006', 'metro-chunk', 'Metro Chunk',
       'Khối đế mạnh, thân giày ôm gọn cho phong cách city utility.',
       'Khối đế mạnh, thân giày ôm gọn cho phong cách city utility.',
       'Mesh, nubuck tổng hợp và EVA', 'FEMALE', 1690000, NULL, 'ACTIVE', 0, '2026-08-01 00:00:00'),
      (7, 2, 'SVL-007', 'studio-silver', 'Studio Silver',
       'Bề mặt ánh bạc tinh tế, cân bằng giữa hiệu năng và thời trang.',
       'Bề mặt ánh bạc tinh tế, cân bằng giữa hiệu năng và thời trang.',
       'Mesh ánh kim và cao su nhẹ', 'FEMALE', 1750000, NULL, 'ACTIVE', 0, '2026-10-01 00:00:00'),
      (8, 3, 'SVL-008', 'everyday-court', 'Everyday Court',
       'Đôi giày court gọn gàng cho lịch trình hằng ngày.',
       'Đôi giày court gọn gàng cho lịch trình hằng ngày.',
       'Da tổng hợp mềm và cao su', 'MALE', 1290000, 1490000, 'ACTIVE', 0, '2026-08-01 00:00:00'),
      (9, 1, 'SVL-009', 'pace-control', 'Pace Control',
       'Đế rocker chuyển bước mượt và ổn định trong nhịp chạy dài.',
       'Đế rocker chuyển bước mượt và ổn định trong nhịp chạy dài.',
       'Engineered mesh và foam rocker', 'UNISEX', 1990000, NULL, 'ACTIVE', 0, '2026-08-01 00:00:00'),
      (10, 2, 'SVL-010', 'night-shift', 'Night Shift',
       'Phom trail thành thị với độ bám tốt trong nhiều điều kiện.',
       'Phom trail thành thị với độ bám tốt trong nhiều điều kiện.',
       'Ripstop, mesh và cao su carbon', 'MALE', 1650000, NULL, 'ACTIVE', 0, '2026-08-01 00:00:00'),
      (11, 1, 'SVL-011', 'silver-relay', 'Silver Relay',
       'Tỷ trọng nhẹ và thân giày mềm cho chuyển động linh hoạt.',
       'Tỷ trọng nhẹ và thân giày mềm cho chuyển động linh hoạt.',
       'Open mesh và foam mật độ thấp', 'FEMALE', 1850000, NULL, 'ACTIVE', 0, '2026-10-01 00:00:00'),
      (12, 3, 'SVL-012', 'low-form-mono', 'Low Form Mono',
       'Tỷ lệ tối giản, bề mặt sạch và độ êm vừa đủ cho cả ngày.',
       'Tỷ lệ tối giản, bề mặt sạch và độ êm vừa đủ cho cả ngày.',
       'Da tổng hợp và đế cao su đúc', 'UNISEX', 1450000, NULL, 'ACTIVE', 0, '2026-08-01 00:00:00');

    INSERT INTO product_images
      (product_id, storage_key, media_kind, sprite_index, alt_text, position, is_primary)
    VALUES
      (1, '/images/product-sheet.png', 'LOCAL_SPRITE', 0, 'Vector Run 01', 0, 1),
      (2, '/images/product-sheet.png', 'LOCAL_SPRITE', 1, 'Sector Trail 02', 0, 1),
      (3, '/images/product-sheet.png', 'LOCAL_SPRITE', 2, 'Aero Mesh 03', 0, 1),
      (4, '/images/product-sheet.png', 'LOCAL_SPRITE', 3, 'Court Form 04', 0, 1),
      (5, '/images/product-sheet.png', 'LOCAL_SPRITE', 0, 'Velocity Grid', 0, 1),
      (6, '/images/product-sheet.png', 'LOCAL_SPRITE', 1, 'Metro Chunk', 0, 1),
      (7, '/images/product-sheet.png', 'LOCAL_SPRITE', 2, 'Studio Silver', 0, 1),
      (8, '/images/product-sheet.png', 'LOCAL_SPRITE', 3, 'Everyday Court', 0, 1),
      (9, '/images/product-sheet.png', 'LOCAL_SPRITE', 0, 'Pace Control', 0, 1),
      (10, '/images/product-sheet.png', 'LOCAL_SPRITE', 1, 'Night Shift', 0, 1),
      (11, '/images/product-sheet.png', 'LOCAL_SPRITE', 2, 'Silver Relay', 0, 1),
      (12, '/images/product-sheet.png', 'LOCAL_SPRITE', 3, 'Low Form Mono', 0, 1);

    CREATE TEMPORARY TABLE demo_variant_plan (
      product_id BIGINT UNSIGNED NOT NULL,
      color_id BIGINT UNSIGNED NOT NULL,
      color_suffix VARCHAR(4) NOT NULL,
      color_rank TINYINT NOT NULL,
      total_stock INT NOT NULL,
      unavailable_sizes VARCHAR(40) NOT NULL,
      unavailable_count TINYINT NOT NULL
    );

    INSERT INTO demo_variant_plan VALUES
      (1, 6, 'CB', 1, 27, '36,44', 2), (1, 1, 'WH', 2, 27, '36,44', 2),
      (2, 2, 'BK', 1, 18, '37,38', 2), (2, 3, 'GY', 2, 18, '37,38', 2),
      (3, 4, 'SL', 1, 34, '42,43,44', 3), (3, 3, 'GY', 2, 34, '42,43,44', 3),
      (4, 5, 'CR', 1, 22, '36,41', 2), (4, 1, 'WH', 2, 22, '36,41', 2),
      (5, 6, 'CB', 1, 15, '39', 1), (5, 2, 'BK', 2, 15, '39', 1),
      (6, 2, 'BK', 1, 29, '43,44', 2), (6, 3, 'GY', 2, 29, '43,44', 2),
      (7, 4, 'SL', 1, 12, '36,37', 2), (7, 1, 'WH', 2, 12, '36,37', 2),
      (8, 5, 'CR', 1, 41, '40', 1), (8, 1, 'WH', 2, 41, '40', 1),
      (9, 6, 'CB', 1, 19, '36,42', 2), (9, 3, 'GY', 2, 19, '36,42', 2),
      (10, 2, 'BK', 1, 24, '38,44', 2), (10, 6, 'CB', 2, 24, '38,44', 2),
      (11, 4, 'SL', 1, 17, '41,44', 2), (11, 3, 'GY', 2, 17, '41,44', 2),
      (12, 5, 'CR', 1, 31, '37', 1), (12, 2, 'BK', 2, 31, '37', 1);

    INSERT INTO product_variants
      (product_id, color_id, size_id, sku, stock_quantity, active)
    SELECT d.product_id, d.color_id, d.size_id, d.sku,
           CASE WHEN d.unavailable = 1 THEN 0
                ELSE FLOOR(d.total_stock / d.available_count)
                   + CASE WHEN d.available_rank <= MOD(d.total_stock, d.available_count) THEN 1 ELSE 0 END
           END, 1
    FROM (
      SELECT p.product_id, p.color_id, s.id AS size_id,
             CONCAT(pr.code, '-', p.color_suffix, '-', s.label) AS sku,
             p.total_stock,
             2 * (9 - p.unavailable_count) AS available_count,
             CASE WHEN FIND_IN_SET(s.label, p.unavailable_sizes) > 0 THEN 1 ELSE 0 END AS unavailable,
             ROW_NUMBER() OVER (
               PARTITION BY p.product_id
               ORDER BY CASE WHEN FIND_IN_SET(s.label, p.unavailable_sizes) > 0 THEN 1 ELSE 0 END,
                        p.color_rank, s.sort_order
             ) AS available_rank
      FROM demo_variant_plan p
      JOIN products pr ON pr.id = p.product_id
      CROSS JOIN sizes s
      WHERE s.size_system = 'EU'
    ) d;

    DROP TEMPORARY TABLE demo_variant_plan;

    INSERT INTO inventory_movements
      (variant_id, order_id, delta_quantity, reason, operation_key, actor_id)
    SELECT v.id, NULL, v.stock_quantity, 'INITIAL', CONCAT('OPENING-', v.sku), NULL
    FROM product_variants v
    JOIN products p ON p.id = v.product_id
    WHERE p.code BETWEEN 'SVL-001' AND 'SVL-012'
      AND v.stock_quantity > 0;

    INSERT INTO coupons
      (code, discount_type, discount_value, minimum_subtotal, max_per_customer, active)
    VALUES ('SOLEVA10', 'PERCENT', 10, 0, 1, 0);

    -- ---------------------------------------------------------------------
    -- 3. Dữ liệu cửa hàng mở rộng: tài khoản, 20 sản phẩm, 60 đơn hàng, đánh giá
    -- ---------------------------------------------------------------------
    SET seed_time = UTC_TIMESTAMP(6);
    SET store_hash = '$2a$12$clEHOie4I5Z6e4lwXtMSOuHLcc9hEndarOqiewr.P3frpXVjELp1m';

    CREATE TEMPORARY TABLE seed_store_numbers (n INT PRIMARY KEY);
    INSERT INTO seed_store_numbers
    SELECT a.n + b.n * 10 + 1 FROM
      (SELECT 0 n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
       UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) a
    CROSS JOIN (SELECT 0 n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5) b;

    CREATE TEMPORARY TABLE store_people (
        n INT PRIMARY KEY, full_name VARCHAR(160), email VARCHAR(254), phone VARCHAR(30), address VARCHAR(500)
    );
    INSERT INTO store_people VALUES
    (1,'Nguyễn Minh Anh','minh.anh@example.com','0900000101','28 Đường Số 3, Phường Hiệp Bình, TP. Hồ Chí Minh'),
    (2,'Trần Hoàng Nam','hoang.nam@example.com','0900000102','56 Lê Văn Sỹ, Phường Nhiêu Lộc, TP. Hồ Chí Minh'),
    (3,'Lê Thu Hà','thu.ha@example.com','0900000103','19 Nguyễn Văn Bảo, Phường Hạnh Thông, TP. Hồ Chí Minh'),
    (4,'Phạm Gia Huy','gia.huy@example.com','0900000104','83 Phan Văn Trị, Phường An Nhơn, TP. Hồ Chí Minh'),
    (5,'Võ Ngọc Linh','ngoc.linh@example.com','0900000105','28 Đường Số 3, Phường Hiệp Bình, TP. Hồ Chí Minh'),
    (6,'Đặng Tuấn Kiệt','tuan.kiet@example.com','0900000106','56 Lê Văn Sỹ, Phường Nhiêu Lộc, TP. Hồ Chí Minh'),
    (7,'Bùi Thảo Vy','thao.vy@example.com','0900000107','19 Nguyễn Văn Bảo, Phường Hạnh Thông, TP. Hồ Chí Minh'),
    (8,'Đỗ Quang Minh','quang.minh@example.com','0900000108','83 Phan Văn Trị, Phường An Nhơn, TP. Hồ Chí Minh'),
    (9,'Hồ Bảo Ngọc','bao.ngoc@example.com','0900000109','28 Đường Số 3, Phường Hiệp Bình, TP. Hồ Chí Minh'),
    (10,'Ngô Đức Anh','duc.anh@example.com','0900000110','56 Lê Văn Sỹ, Phường Nhiêu Lộc, TP. Hồ Chí Minh'),
    (11,'Dương Khánh Chi','khanh.chi@example.com','0900000111','19 Nguyễn Văn Bảo, Phường Hạnh Thông, TP. Hồ Chí Minh'),
    (12,'Đinh Nhật Long','nhat.long@example.com','0900000112','83 Phan Văn Trị, Phường An Nhơn, TP. Hồ Chí Minh'),
    (13,'Lý Thanh Trúc','thanh.truc@example.com','0900000113','28 Đường Số 3, Phường Hiệp Bình, TP. Hồ Chí Minh'),
    (14,'Mai Quốc Bảo','quoc.bao@example.com','0900000114','56 Lê Văn Sỹ, Phường Nhiêu Lộc, TP. Hồ Chí Minh'),
    (15,'Tạ Hà My','ha.my@example.com','0900000115','19 Nguyễn Văn Bảo, Phường Hạnh Thông, TP. Hồ Chí Minh'),
    (16,'Cao Anh Khoa','anh.khoa@example.com','0900000116','83 Phan Văn Trị, Phường An Nhơn, TP. Hồ Chí Minh');

    CREATE TEMPORARY TABLE store_product_details (
        n INT PRIMARY KEY, name VARCHAR(180), slug VARCHAR(180), short_description VARCHAR(500), description TEXT
    );
    INSERT INTO store_product_details VALUES
    (1,'Stride Daily','stride-daily','Giày chạy bộ đệm êm, thoáng khí cho lịch tập hằng ngày.','Giày chạy bộ đệm êm, thoáng khí cho lịch tập hằng ngày. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (2,'Tempo Pro','tempo-pro','Giày chạy bộ nhẹ, hỗ trợ chuyển bước linh hoạt khi tăng tốc.','Giày chạy bộ nhẹ, hỗ trợ chuyển bước linh hoạt khi tăng tốc. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (3,'Breeze Runner','breeze-runner','Thân giày lưới mềm, tạo cảm giác nhẹ chân khi vận động.','Thân giày lưới mềm, tạo cảm giác nhẹ chân khi vận động. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (4,'Urban Court','urban-court','Sneaker cổ thấp với đường nét gọn gàng, dễ phối trang phục.','Sneaker cổ thấp với đường nét gọn gàng, dễ phối trang phục. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (5,'Peak Trail','peak-trail','Giày đế bám đa hướng cho những cung đường nhiều bề mặt.','Giày đế bám đa hướng cho những cung đường nhiều bề mặt. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (6,'Flex Training','flex-training','Giày tập luyện linh hoạt, ôm chân và giữ thăng bằng khi chuyển động.','Giày tập luyện linh hoạt, ôm chân và giữ thăng bằng khi chuyển động. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (7,'Cloud Pace','cloud-pace','Đệm foam êm và phom giày vừa vặn cho các buổi chạy nhẹ.','Đệm foam êm và phom giày vừa vặn cho các buổi chạy nhẹ. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (8,'Classic Low','classic-low','Thiết kế cổ thấp cổ điển dành cho lịch trình hằng ngày.','Thiết kế cổ thấp cổ điển dành cho lịch trình hằng ngày. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (9,'Marathon Elite','marathon-elite','Giày chạy đường dài với phần đệm và thân lưới thoáng khí.','Giày chạy đường dài với phần đệm và thân lưới thoáng khí. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (10,'Canvas Weekend','canvas-weekend','Giày đi phố phong cách tối giản, gọn nhẹ và dễ kết hợp.','Giày đi phố phong cách tối giản, gọn nhẹ và dễ kết hợp. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (11,'Court Motion','court-motion','Thiết kế thể thao hiện đại, phù hợp vận động và đi lại.','Thiết kế thể thao hiện đại, phù hợp vận động và đi lại. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (12,'Terrain Grip','terrain-grip','Phần đế chắc chắn, hỗ trợ độ bám trên nhiều địa hình.','Phần đế chắc chắn, hỗ trợ độ bám trên nhiều địa hình. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (13,'Coast Sandal','coast-sandal','Sandal quai ngang với đế êm cho những ngày di chuyển nhẹ nhàng.','Sandal quai ngang với đế êm cho những ngày di chuyển nhẹ nhàng. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (14,'Soft Slide','soft-slide','Dép quai ngang nhẹ, dễ vệ sinh và thuận tiện sử dụng.','Dép quai ngang nhẹ, dễ vệ sinh và thuận tiện sử dụng. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (15,'City Strap','city-strap','Sandal quai điều chỉnh, vừa vặn cho những buổi dạo phố.','Sandal quai điều chỉnh, vừa vặn cho những buổi dạo phố. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (16,'Mono Limited','mono-limited','Sneaker đơn sắc với đường nét tinh gọn và đế cao su.','Sneaker đơn sắc với đường nét tinh gọn và đế cao su. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (17,'Prototype Runner','prototype-runner','Thiết kế giày chạy bộ mới đang hoàn thiện bộ sưu tập.','Thiết kế giày chạy bộ mới đang hoàn thiện bộ sưu tập. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (18,'Studio Concept','studio-concept','Thiết kế sneaker mới với phom tối giản và màu trung tính.','Thiết kế sneaker mới với phom tối giản và màu trung tính. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (19,'Heritage 2025','heritage-2025','Thiết kế thể thao thuộc bộ sưu tập Heritage 2025.','Thiết kế thể thao thuộc bộ sưu tập Heritage 2025. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.'),
    (20,'Retro Court','retro-court','Sneaker cảm hứng sân đấu cổ điển với thân giày mềm.','Sneaker cảm hứng sân đấu cổ điển với thân giày mềm. Chọn màu và kích cỡ phù hợp trước khi đặt hàng. Vệ sinh bằng khăn mềm, tránh ngâm nước và phơi trực tiếp dưới nắng gắt.');

    CREATE TEMPORARY TABLE store_categories (
        suffix VARCHAR(20) PRIMARY KEY, slug VARCHAR(180), name VARCHAR(160), description VARCHAR(2000)
    );
    INSERT INTO store_categories VALUES
    ('RUN','chay-hieu-nang','Giày chạy hiệu năng','Giày chạy bộ cho các buổi tập hằng ngày và cự ly dài.'),
    ('SPORT','tap-luyen','Giày tập luyện','Thiết kế linh hoạt cho vận động và các buổi tập thể thao.'),
    ('CITY','sneaker-do-thi','Sneaker đô thị','Giày đi phố dễ phối với trang phục thường ngày.'),
    ('SANDAL','giay-dep-mua-he','Giày dép mùa hè','Sandal và dép gọn nhẹ, thoải mái khi di chuyển.'),
    ('ARCHIVE','bo-suu-tap-luu-tru','Bộ sưu tập lưu trữ','Những thiết kế thuộc các bộ sưu tập trước.');

    CREATE TEMPORARY TABLE store_pages (slug VARCHAR(180) PRIMARY KEY, title VARCHAR(200), body LONGTEXT);
    INSERT INTO store_pages VALUES
    ('about','Giới thiệu SOLEVA','SOLEVA mang đến những thiết kế giày dép phù hợp với nhịp sống hằng ngày, từ giày chạy bộ và tập luyện đến sneaker đi phố, sandal và dép. Khám phá sản phẩm theo phong cách, màu sắc và kích cỡ để tìm đôi giày phù hợp với bạn.'),
    ('size-guide','Hướng dẫn chọn size','Đặt chân lên mặt phẳng, đo từ gót đến đầu ngón dài nhất của cả hai chân và sử dụng số đo lớn hơn. Đối chiếu hướng dẫn kích cỡ của từng sản phẩm trước khi chọn size. Nếu thường mang tất dày hoặc thích cảm giác rộng, hãy trao đổi với cửa hàng để được tư vấn. Các mẫu trong catalog sử dụng hệ kích cỡ EU.'),
    ('shipping','Chính sách giao hàng','Miễn phí giao hàng với tiền hàng từ 1.500.000 đồng trước giảm giá. Đơn dưới mức này có phí vận chuyển 30.000 đồng. Thông tin người nhận và địa chỉ được xác nhận khi đặt hàng; tiến độ xử lý được cập nhật trong mục Đơn hàng của bạn. Thời gian giao dự kiến được cửa hàng xác nhận theo địa chỉ nhận hàng.'),
    ('returns','Chính sách đổi trả','Nếu cần đổi kích cỡ hoặc có vấn đề với sản phẩm đã nhận, hãy liên hệ SOLEVA và cung cấp mã đơn, tình trạng sản phẩm cùng ảnh liên quan. Cửa hàng kiểm tra yêu cầu và hướng dẫn phương án xử lý phù hợp. Đơn chưa giao có thể được yêu cầu hủy khi trạng thái cho phép. Khoản tiền đã thanh toán của đơn hủy được hoàn sau khi đối soát.'),
    ('privacy','Chính sách bảo mật','Thông tin tài khoản và thông tin người nhận được sử dụng để xử lý đơn hàng, giao nhận và hỗ trợ sau mua. Bạn có thể cập nhật hồ sơ, đổi mật khẩu và quản lý thông tin liên hệ trong mục Tài khoản. Vui lòng giữ kín mật khẩu và mã xác thực; liên hệ cửa hàng khi phát hiện thông tin không chính xác hoặc cần hỗ trợ về dữ liệu cá nhân.'),
    ('terms','Điều khoản mua hàng','Kiểm tra sản phẩm, màu, kích cỡ, số lượng, địa chỉ và tổng tiền trước khi xác nhận đơn. Mã ưu đãi được áp dụng khi đơn đáp ứng điều kiện và còn lượt sử dụng. Khi thanh toán chuyển khoản, sử dụng đúng số tiền và nội dung thanh toán được cung cấp. Trạng thái thanh toán được cập nhật sau khi cửa hàng đối soát. Theo dõi lịch sử xử lý trong mục Đơn hàng.');

    INSERT INTO users (role_id,full_name,email,normalized_email,phone,password_hash,address,
                       date_of_birth,status,customer_group,created_at,updated_at)
    SELECT r.id, u.full_name, u.email, u.email, u.phone, store_hash,
           '12 Nguyễn Văn Bảo, Phường Hạnh Thông, TP. Hồ Chí Minh',
           '1995-05-15','ACTIVE','NEW',seed_time - INTERVAL 180 DAY,seed_time - INTERVAL 180 DAY
    FROM roles r CROSS JOIN (
        SELECT 'Quản trị SOLEVA' full_name, 'admin@soleva.test' email, '0900000001' phone
        UNION ALL SELECT 'Nhân viên SOLEVA','staff@soleva.test','0900000002'
    ) u WHERE r.code = 'ADMIN';
    SET admin_id = (SELECT id FROM users WHERE normalized_email = 'admin@soleva.test');

    INSERT INTO users (role_id,full_name,email,normalized_email,phone,password_hash,address,
                       date_of_birth,status,customer_group,created_at,updated_at)
    SELECT r.id,p.full_name,p.email,p.email,p.phone,IF(p.n=14,NULL,store_hash),p.address,
           DATE_ADD('1990-01-01',INTERVAL p.n*167 DAY),
           CASE p.n WHEN 13 THEN 'LOCKED' WHEN 14 THEN 'INVITED' ELSE 'ACTIVE' END,
           CASE WHEN p.n<=4 THEN 'VIP' WHEN p.n<=12 THEN 'REGULAR' ELSE 'NEW' END,
           seed_time-INTERVAL (120+p.n) DAY,seed_time-INTERVAL (120+p.n) DAY
    FROM store_people p JOIN roles r ON r.code='CUSTOMER';

    INSERT INTO categories(code,slug,name,description,active,display_order,created_at,updated_at)
    SELECT CONCAT('SV-',suffix),slug,name,description,suffix<>'ARCHIVE',
           10+FIELD(suffix,'RUN','SPORT','CITY','SANDAL','ARCHIVE'),seed_time-INTERVAL 160 DAY,seed_time-INTERVAL 160 DAY
    FROM store_categories;

    CREATE TEMPORARY TABLE seed_store_products (
        n INT PRIMARY KEY, category_code VARCHAR(64), name VARCHAR(180), price DECIMAL(19,0),
        gender VARCHAR(16), color1 VARCHAR(40), color2 VARCHAR(40), sprite_index INT
    );
    INSERT INTO seed_store_products VALUES
    (1,'SV-RUN','Stride Daily',1190000,'UNISEX','COBALT','WHITE',0),
    (2,'SV-RUN','Tempo Pro',1890000,'MALE','BLACK','COBALT',0),
    (3,'SV-RUN','Breeze Runner',1490000,'FEMALE','SILVER','GRAY',2),
    (4,'SV-CITY','Urban Court',990000,'UNISEX','CREAM','WHITE',3),
    (5,'SV-SPORT','Peak Trail',1790000,'MALE','BLACK','GRAY',1),
    (6,'SV-SPORT','Flex Training',1390000,'UNISEX','WHITE','BLACK',1),
    (7,'SV-RUN','Cloud Pace',1690000,'FEMALE','SILVER','WHITE',2),
    (8,'SV-CITY','Classic Low',1090000,'MALE','CREAM','BLACK',3),
    (9,'SV-RUN','Marathon Elite',2290000,'UNISEX','COBALT','GRAY',0),
    (10,'SV-CITY','Canvas Weekend',790000,'UNISEX','WHITE','CREAM',3),
    (11,'SV-SPORT','Court Motion',1590000,'FEMALE','SILVER','BLACK',2),
    (12,'SV-SPORT','Terrain Grip',1990000,'MALE','BLACK','COBALT',1),
    (13,'SV-SANDAL','Coast Sandal',590000,'UNISEX','BLACK','CREAM',3),
    (14,'SV-SANDAL','Soft Slide',290000,'UNISEX','WHITE','BLACK',3),
    (15,'SV-SANDAL','City Strap',690000,'FEMALE','CREAM','WHITE',3),
    (16,'SV-CITY','Mono Limited',1290000,'UNISEX','BLACK','WHITE',3),
    (17,'SV-RUN','Prototype Runner',NULL,NULL,'COBALT','WHITE',0),
    (18,'SV-CITY','Studio Concept',NULL,NULL,'CREAM','BLACK',3),
    (19,'SV-ARCHIVE','Heritage 2025',890000,'UNISEX','GRAY','BLACK',1),
    (20,'SV-ARCHIVE','Retro Court',950000,'MALE','CREAM','WHITE',3);

    INSERT INTO products(category_id,code,slug,name,short_description,description,material,gender,
                         price,compare_at_price,lifecycle_status,is_demo,published_at,created_at,updated_at)
    SELECT c.id,CONCAT('SV-',100+p.n),d.slug,
           d.name,d.short_description,d.description,
           CASE WHEN p.n BETWEEN 13 AND 15 THEN 'EVA và quai tổng hợp' ELSE 'Mesh, da tổng hợp và đế cao su' END,
           p.gender,p.price,CASE WHEN MOD(p.n,4)=0 AND p.price IS NOT NULL THEN p.price+200000 ELSE NULL END,
           CASE WHEN p.n IN (17,18) THEN 'DRAFT' WHEN p.n >= 19 THEN 'INACTIVE' ELSE 'ACTIVE' END,0,
           CASE WHEN p.n IN (17,18) THEN NULL WHEN p.n BETWEEN 13 AND 16 THEN seed_time-INTERVAL (p.n-12) DAY
                ELSE seed_time-INTERVAL 120 DAY END,
           seed_time - INTERVAL 150 DAY,seed_time
    FROM seed_store_products p JOIN categories c ON c.code=p.category_code JOIN store_product_details d ON d.n=p.n;

    INSERT INTO product_images(product_id,color_id,storage_key,media_kind,sprite_index,alt_text,
                               position,is_primary,content_type,created_at)
    SELECT p.id,c.id,'/images/product-sheet.png','LOCAL_SPRITE',d.sprite_index,
           CONCAT(d.name,' - màu ',c.name),
           rank.n-1,rank.n=1,'image/png',seed_time - INTERVAL 150 DAY
    FROM seed_store_products d JOIN products p ON p.code=CONCAT('SV-',100+d.n)
    JOIN seed_store_numbers rank ON rank.n <= 2
    JOIN colors c ON c.code=CASE rank.n WHEN 1 THEN d.color1 ELSE d.color2 END
    WHERE d.n NOT IN (17,18);

    INSERT INTO product_variants(product_id,color_id,size_id,sku,stock_quantity,stock_initialized,active,created_at,updated_at)
    SELECT p.id,c.id,s.id,CONCAT(p.code,'-',c.code,'-',s.label),
           CASE WHEN d.n=16 OR s.label IN ('36','44') THEN 0
                WHEN s.label='37' THEN 3 WHEN s.label='43' THEN 8 ELSE 35+MOD(d.n,10) END,
           1,NOT (d.n=15 AND s.label='43'),seed_time - INTERVAL 150 DAY,seed_time
    FROM seed_store_products d JOIN products p ON p.code=CONCAT('SV-',100+d.n)
    JOIN colors c ON c.code IN (d.color1,d.color2)
    JOIN sizes s ON s.code IN ('EU-36','EU-37','EU-38','EU-39','EU-40','EU-41','EU-42','EU-43','EU-44')
    WHERE d.n NOT IN (17,18);

    INSERT INTO coupons(code,discount_type,discount_value,max_discount_amount,minimum_subtotal,
                        starts_at,ends_at,max_redemptions,max_per_customer,active,created_at) VALUES
    ('WELCOME10','PERCENT',10,200000,500000,seed_time-INTERVAL 90 DAY,seed_time+INTERVAL 90 DAY,1000,20,1,seed_time-INTERVAL 90 DAY),
    ('SAVE100K','FIXED',100000,NULL,1000000,seed_time-INTERVAL 90 DAY,seed_time+INTERVAL 90 DAY,1000,20,1,seed_time-INTERVAL 90 DAY),
    ('SUMMER15','PERCENT',15,300000,1000000,seed_time-INTERVAL 90 DAY,seed_time-INTERVAL 1 DAY,100,1,1,seed_time-INTERVAL 90 DAY),
    ('WEEKEND20','PERCENT',20,400000,1500000,seed_time+INTERVAL 7 DAY,seed_time+INTERVAL 30 DAY,100,1,1,seed_time),
    ('THANKYOU50','FIXED',50000,NULL,500000,NULL,NULL,100,1,0,seed_time),
    ('MEMBER100','FIXED',100000,NULL,1000000,seed_time-INTERVAL 90 DAY,seed_time+INTERVAL 90 DAY,1,1,1,seed_time-INTERVAL 90 DAY);

    CREATE TEMPORARY TABLE seed_store_orders (
        n INT PRIMARY KEY, order_code VARCHAR(50), email VARCHAR(254), status VARCHAR(32),
        method VARCHAR(20), payment_status VARCHAR(24), coupon_code VARCHAR(60), ordered_at DATETIME(6)
    );
    INSERT INTO seed_store_orders
    SELECT n,CONCAT('SV-',LPAD(n,6,'0')),(SELECT email FROM store_people WHERE store_people.n=MOD(seed_store_numbers.n-1,12)+1),
        CASE WHEN n<=36 THEN 'COMPLETED' WHEN n<=42 THEN 'SHIPPING' WHEN n<=48 THEN 'CONFIRMED'
             WHEN n<=54 THEN 'PENDING_CONFIRMATION' ELSE 'CANCELLED' END,
        CASE WHEN n BETWEEN 49 AND 56 OR MOD(n,2)=1 AND n<55 THEN 'COD' ELSE 'BANK_QR' END,
        CASE WHEN n<=36 THEN 'PAID' WHEN n<=48 AND MOD(n,2)=0 THEN 'PAID'
             WHEN n<=54 THEN 'UNPAID' WHEN n<=56 THEN 'CANCELLED'
             WHEN n<=58 THEN 'REFUND_PENDING' ELSE 'REFUNDED' END,
        CASE WHEN n=36 THEN 'MEMBER100' WHEN MOD(n,3)=0 THEN 'WELCOME10'
             WHEN MOD(n,3)=1 AND MOD(n-1,12)+1 NOT IN (10) THEN 'SAVE100K' ELSE NULL END,
        CASE WHEN n<=36 THEN seed_time - INTERVAL (MOD(n-1,27)+3) DAY
             WHEN n<=42 THEN seed_time - INTERVAL (MOD(n,3)+1) DAY
             WHEN n<=48 THEN seed_time - INTERVAL (MOD(n,3)+4) HOUR
             WHEN n<=54 THEN seed_time - INTERVAL (n-48) MINUTE
             ELSE seed_time - INTERVAL (n-54) DAY END
    FROM seed_store_numbers;

    CREATE TEMPORARY TABLE seed_store_lines (
        order_n INT, variant_id BIGINT UNSIGNED, quantity INT, unit_price DECIMAL(19,0),
        PRIMARY KEY(order_n,variant_id)
    );
    INSERT INTO seed_store_lines
    SELECT o.n,v.id,CASE WHEN MOD(o.n,7)=0 AND line.n=1 THEN 2 ELSE 1 END,p.price
    FROM seed_store_orders o JOIN seed_store_numbers line ON line.n=1 OR (line.n=2 AND MOD(o.n,4)=0)
    JOIN seed_store_products d ON d.n=MOD(o.n-1+(line.n-1)*5,12)+1
    JOIN products p ON p.code=CONCAT('SV-',100+d.n)
    JOIN colors c ON c.code=d.color1
    JOIN sizes s ON s.code=CONCAT('EU-',38+MOD(o.n+line.n,5))
    JOIN product_variants v ON v.product_id=p.id AND v.color_id=c.id AND v.size_id=s.id;

    INSERT INTO orders(order_code,user_id,coupon_id,coupon_code_snapshot,recipient_name,recipient_email,
        recipient_phone,shipping_address,customer_note,status,payment_method,subtotal,discount_amount,
        shipping_fee,total_amount,free_shipping_threshold_snapshot,base_shipping_fee_snapshot,
        coupon_policy_snapshot,stock_restored_at,ordered_at,updated_at)
    SELECT d.order_code,u.id,c.id,c.code,u.full_name,u.email,u.phone,u.address,
        'Vui lòng liên hệ trước khi giao hàng.',d.status,d.method,
        t.subtotal,
        CASE WHEN c.id IS NULL THEN 0 WHEN c.discount_type='FIXED' THEN LEAST(t.subtotal,c.discount_value)
             ELSE LEAST(ROUND(t.subtotal*c.discount_value/100,0),COALESCE(c.max_discount_amount,t.subtotal)) END,
        IF(t.subtotal>=1500000,0,30000),
        t.subtotal - CASE WHEN c.id IS NULL THEN 0 WHEN c.discount_type='FIXED' THEN LEAST(t.subtotal,c.discount_value)
             ELSE LEAST(ROUND(t.subtotal*c.discount_value/100,0),COALESCE(c.max_discount_amount,t.subtotal)) END
             + IF(t.subtotal>=1500000,0,30000),1500000,30000,
        CASE WHEN c.id IS NULL THEN NULL ELSE JSON_OBJECT('id',c.id,'code',c.code,'type',c.discount_type,
             'value',c.discount_value,'maximum',c.max_discount_amount,'minimum',c.minimum_subtotal) END,
        IF(d.status='CANCELLED',d.ordered_at+INTERVAL 1 HOUR,NULL),d.ordered_at,
        CASE d.status WHEN 'COMPLETED' THEN d.ordered_at+INTERVAL 2 DAY
             WHEN 'SHIPPING' THEN d.ordered_at+INTERVAL 2 HOUR WHEN 'CONFIRMED' THEN d.ordered_at+INTERVAL 30 MINUTE
             WHEN 'CANCELLED' THEN d.ordered_at+INTERVAL 1 HOUR ELSE d.ordered_at END
    FROM seed_store_orders d JOIN users u ON u.normalized_email=d.email
    JOIN (SELECT order_n,SUM(quantity*unit_price) subtotal FROM seed_store_lines GROUP BY order_n) t ON t.order_n=d.n
    LEFT JOIN coupons c ON c.code=d.coupon_code;

    INSERT INTO order_items(order_id,variant_id,product_code_snapshot,sku_snapshot,product_name_snapshot,
        color_name_snapshot,size_label_snapshot,image_storage_key_snapshot,image_media_kind_snapshot,
        image_sprite_index_snapshot,quantity,unit_price,line_total)
    SELECT o.id,v.id,p.code,v.sku,p.name,c.name,s.label,i.storage_key,i.media_kind,i.sprite_index,l.quantity,l.unit_price,l.quantity*l.unit_price
    FROM seed_store_lines l JOIN seed_store_orders d ON d.n=l.order_n JOIN orders o ON o.order_code=d.order_code
    JOIN product_variants v ON v.id=l.variant_id JOIN products p ON p.id=v.product_id
    JOIN colors c ON c.id=v.color_id JOIN sizes s ON s.id=v.size_id
    JOIN product_images i ON i.product_id=p.id AND i.is_primary=1;

    INSERT INTO inventory_movements(variant_id,delta_quantity,reason,operation_key,actor_id,occurred_at)
    SELECT v.id,v.stock_quantity+COALESCE(sold.quantity,0),'INITIAL',CONCAT('OPENING-',v.sku),admin_id,seed_time-INTERVAL 150 DAY
    FROM product_variants v JOIN products p ON p.id=v.product_id
    LEFT JOIN (SELECT i.variant_id,SUM(i.quantity) quantity FROM order_items i JOIN orders o ON o.id=i.order_id
               JOIN seed_store_orders d ON d.order_code=o.order_code WHERE o.status<>'CANCELLED' GROUP BY i.variant_id) sold ON sold.variant_id=v.id
    WHERE p.code BETWEEN 'SV-101' AND 'SV-120' AND v.stock_quantity+COALESCE(sold.quantity,0)>0;

    INSERT INTO inventory_movements(variant_id,order_id,delta_quantity,reason,operation_key,actor_id,occurred_at)
    SELECT i.variant_id,o.id,-i.quantity,'ORDER_PLACED',CONCAT('PLACE-',o.id,'-',i.variant_id),o.user_id,o.ordered_at
    FROM order_items i JOIN orders o ON o.id=i.order_id JOIN seed_store_orders d ON d.order_code=o.order_code;

    INSERT INTO inventory_movements(variant_id,order_id,delta_quantity,reason,operation_key,actor_id,occurred_at)
    SELECT i.variant_id,o.id,i.quantity,'ORDER_CANCELLED',CONCAT('cancel-',o.id,'-',i.variant_id),admin_id,o.stock_restored_at
    FROM order_items i JOIN orders o ON o.id=i.order_id JOIN seed_store_orders d ON d.order_code=o.order_code WHERE o.status='CANCELLED';

    INSERT INTO order_status_history(order_id,from_status,to_status,actor_id,actor_name_snapshot,reason,occurred_at)
    SELECT o.id,NULL,'PENDING_CONFIRMATION',u.id,u.full_name,'Đặt hàng',o.ordered_at
    FROM orders o JOIN seed_store_orders d ON d.order_code=o.order_code JOIN users u ON u.id=o.user_id;

    INSERT INTO order_status_history(order_id,from_status,to_status,actor_id,actor_name_snapshot,reason,occurred_at)
    SELECT o.id,'PENDING_CONFIRMATION','CONFIRMED',admin_id,'Quản trị SOLEVA','Xác nhận đơn hàng',o.ordered_at+INTERVAL 30 MINUTE
    FROM orders o JOIN seed_store_orders d ON d.order_code=o.order_code WHERE o.status IN ('CONFIRMED','SHIPPING','COMPLETED','CANCELLED');

    INSERT INTO order_status_history(order_id,from_status,to_status,actor_id,actor_name_snapshot,reason,occurred_at)
    SELECT o.id,'CONFIRMED','SHIPPING',admin_id,'Quản trị SOLEVA','Bàn giao đơn vị vận chuyển',o.ordered_at+INTERVAL 2 HOUR
    FROM orders o JOIN seed_store_orders d ON d.order_code=o.order_code WHERE o.status IN ('SHIPPING','COMPLETED');

    INSERT INTO order_status_history(order_id,from_status,to_status,actor_id,actor_name_snapshot,reason,occurred_at)
    SELECT o.id,'SHIPPING','COMPLETED',admin_id,'Quản trị SOLEVA','Giao hàng hoàn tất',o.ordered_at+INTERVAL 2 DAY
    FROM orders o JOIN seed_store_orders d ON d.order_code=o.order_code WHERE o.status='COMPLETED';

    INSERT INTO order_status_history(order_id,from_status,to_status,actor_id,actor_name_snapshot,reason,occurred_at)
    SELECT o.id,'CONFIRMED','CANCELLED',admin_id,'Quản trị SOLEVA','Khách yêu cầu hủy đơn hàng',o.stock_restored_at
    FROM orders o JOIN seed_store_orders d ON d.order_code=o.order_code WHERE o.status='CANCELLED';

    INSERT INTO order_requests(user_id,idempotency_key,request_fingerprint,order_id,created_at,expires_at)
    SELECT o.user_id,CONCAT('checkout-',d.n),SHA2(CONCAT('checkout-',d.n),256),o.id,o.ordered_at,o.ordered_at+INTERVAL 7 DAY
    FROM orders o JOIN seed_store_orders d ON d.order_code=o.order_code;

    INSERT INTO coupon_redemptions(coupon_id,user_id,order_id,status,discount_amount,redeemed_at,reversed_at)
    SELECT o.coupon_id,o.user_id,o.id,IF(o.status='CANCELLED','REVERSED','USED'),o.discount_amount,o.ordered_at,o.stock_restored_at
    FROM orders o JOIN seed_store_orders d ON d.order_code=o.order_code WHERE o.coupon_id IS NOT NULL;

    UPDATE coupons c SET redemption_count=(SELECT COUNT(*) FROM coupon_redemptions r WHERE r.coupon_id=c.id AND r.status='USED')
    WHERE c.code IN ('WELCOME10','SAVE100K','MEMBER100');

    INSERT INTO payments(order_id,method,amount,status,reference,due_at,confirmed_by,confirmed_at,created_at,updated_at)
    SELECT o.id,d.method,o.total_amount,d.payment_status,CONCAT(o.order_code,'-R0'),
        IF(d.method='BANK_QR',o.ordered_at+INTERVAL 30 MINUTE,NULL),
        IF(d.payment_status IN ('PAID','REFUND_PENDING','REFUNDED'),admin_id,NULL),
        CASE WHEN d.payment_status NOT IN ('PAID','REFUND_PENDING','REFUNDED') THEN NULL
             WHEN d.method='COD' THEN o.updated_at ELSE o.ordered_at+INTERVAL 20 MINUTE END,
        o.ordered_at,o.updated_at
    FROM orders o JOIN seed_store_orders d ON d.order_code=o.order_code;

    INSERT INTO payment_events(payment_id,source,external_event_key,event_type,amount,reference,payload,processing_status,received_at,processed_at)
    SELECT p.id,IF(p.method='COD','MANUAL_COD','MANUAL_BANK_QR'),CONCAT('RCPT-',o.order_code),
        'PAYMENT_RECEIVED',p.amount,p.reference,JSON_OBJECT('source','STORE_SEED','actorId',admin_id,'paymentRevision',0),'PROCESSED',p.confirmed_at,p.confirmed_at
    FROM payments p JOIN orders o ON o.id=p.order_id JOIN seed_store_orders d ON d.order_code=o.order_code WHERE p.confirmed_at IS NOT NULL;

    INSERT INTO refunds(payment_id,operation_key,amount,status,reason,reference,confirmed_by,confirmed_at,created_at)
    SELECT p.id,CONCAT('cancel-',o.id),p.amount,IF(d.n<=58,'PENDING','COMPLETED'),
        'Hoàn tiền cho đơn hàng đã hủy',IF(d.n<=58,NULL,CONCAT('RFND-',o.order_code)),
        IF(d.n<=58,NULL,admin_id),IF(d.n<=58,NULL,o.ordered_at+INTERVAL 2 HOUR),o.stock_restored_at
    FROM payments p JOIN orders o ON o.id=p.order_id JOIN seed_store_orders d ON d.order_code=o.order_code WHERE d.n>=57;

    INSERT INTO refunds(payment_id,operation_key,amount,status,reason,created_at)
    SELECT p.id,CONCAT('FAILED-',o.id),p.amount,'FAILED','Giao dịch hoàn tiền chưa thành công',o.stock_restored_at
    FROM payments p JOIN orders o ON o.id=p.order_id JOIN seed_store_orders d ON d.order_code=o.order_code WHERE d.n=58;

    INSERT INTO payment_events(payment_id,source,external_event_key,event_type,amount,reference,payload,processing_status,received_at,processed_at)
    SELECT r.payment_id,'MANUAL_BANK_QR',r.reference,'REFUND_COMPLETED',r.amount,p.reference,
        JSON_OBJECT('source','STORE_SEED','actorId',admin_id),'PROCESSED',r.confirmed_at,r.confirmed_at
    FROM refunds r JOIN payments p ON p.id=r.payment_id JOIN orders o ON o.id=p.order_id
    JOIN seed_store_orders d ON d.order_code=o.order_code WHERE r.status='COMPLETED';

    INSERT INTO wishlist_items(user_id,product_id,created_at)
    SELECT u.id,p.id,seed_time - INTERVAL MOD(n.n,7) DAY
    FROM seed_store_numbers n JOIN users u ON u.normalized_email=(SELECT email FROM store_people WHERE store_people.n=MOD(n.n-1,12)+1)
    JOIN products p ON p.code=CONCAT('SV-',101+MOD(n.n-1+FLOOR((n.n-1)/12)*3,16)) WHERE n.n<=36;

    INSERT INTO reviews(user_id,product_id,order_item_id,rating,title,content,status,created_at,updated_at)
    SELECT o.user_id,v.product_id,i.id,3+MOD(d.n,3),'Đánh giá sản phẩm',
        ELT(MOD(d.n,4)+1,'Giày vừa chân, dễ phối đồ.','Đệm êm khi đi bộ hằng ngày.',
            'Màu sắc hợp ý, sẽ tham khảo thêm mẫu khác.','Phom hơi ôm, nên xem bảng size trước khi chọn.'),
        CASE MOD(d.n,5) WHEN 0 THEN 'PENDING' WHEN 1 THEN 'REJECTED' ELSE 'APPROVED' END,
        o.updated_at+INTERVAL 1 HOUR,o.updated_at+INTERVAL 1 HOUR
    FROM order_items i JOIN orders o ON o.id=i.order_id JOIN seed_store_orders d ON d.order_code=o.order_code
    JOIN product_variants v ON v.id=i.variant_id WHERE o.status='COMPLETED';

    INSERT INTO newsletter_subscriptions(email,normalized_email,status,consent_source,consent_at,
        confirm_token_hash,confirm_expires_at,unsubscribe_token_hash,created_at,updated_at)
    SELECT p.email,p.email,
        CASE WHEN n<=8 THEN 'ACTIVE' WHEN n<=10 THEN 'PENDING' ELSE 'UNSUBSCRIBED' END,
        'footer-newsletter',IF(n<=8 OR n>10,seed_time-INTERVAL 20 DAY,NULL),
        IF(n BETWEEN 9 AND 10,SHA2(CONCAT('newsletter-confirm-',n),256),NULL),
        IF(n BETWEEN 9 AND 10,seed_time-INTERVAL 1 DAY,NULL),NULL,seed_time-INTERVAL 20 DAY,seed_time-INTERVAL 10 DAY
    FROM store_people p WHERE n<=12;

    INSERT INTO contact_messages(name,email,phone,subject,message,status,handled_by,handled_at,created_at)
    SELECT p.full_name,p.email,p.phone,
        ELT(MOD(n,4)+1,'Tư vấn chọn size','Hỏi về giao hàng','Hướng dẫn bảo quản giày','Hỏi điều kiện đổi size'),
        CONCAT('Tôi muốn được tư vấn ',ELT(MOD(n,4)+1,'size phù hợp khi chiều dài chân 25 cm.',
             'thời gian nhận hàng và phí vận chuyển.','cách vệ sinh giày sau khi đi mưa.','quy trình đổi sang size lớn hơn.')),
        ELT(MOD(n-1,3)+1,'NEW','IN_PROGRESS','RESOLVED'),IF(MOD(n-1,3)=0,NULL,admin_id),
        IF(MOD(n-1,3)=2,seed_time-INTERVAL n DAY+INTERVAL 2 HOUR,NULL),seed_time-INTERVAL n DAY
    FROM store_people p WHERE n<=12;

    INSERT INTO content_pages(slug,title,body,published,updated_by,created_at,updated_at)
    SELECT d.slug,d.title,d.body,1,admin_id,seed_time,seed_time FROM store_pages d;

    INSERT INTO audit_logs(actor_id,action,entity_type,entity_id,change_summary,occurred_at)
    SELECT h.actor_id,CONCAT('ORDER_',h.to_status),'ORDER',CAST(h.order_id AS CHAR),
        JSON_OBJECT('source','STORE_SEED','from',h.from_status,'to',h.to_status,'reason',h.reason),h.occurred_at
    FROM order_status_history h JOIN orders o ON o.id=h.order_id JOIN seed_store_orders d ON d.order_code=o.order_code;

    INSERT INTO audit_logs(actor_id,action,entity_type,entity_id,change_summary,occurred_at)
    VALUES (admin_id,'STORE_SEED_COMPLETED','STORE_SEED','soleva-store-v2',
            JSON_OBJECT('source','STORE_SEED','version',2,'products',32,'variants',540,'customers',16,'orders',60,'seededAt',seed_time),seed_time);

    DROP TEMPORARY TABLE store_pages;
    DROP TEMPORARY TABLE store_people;
    DROP TEMPORARY TABLE store_product_details;
    DROP TEMPORARY TABLE store_categories;
    DROP TEMPORARY TABLE seed_store_lines;
    DROP TEMPORARY TABLE seed_store_orders;
    DROP TEMPORARY TABLE seed_store_products;
    DROP TEMPORARY TABLE seed_store_numbers;
    COMMIT;
    SELECT 'Installed SOLEVA data: 18 users, 32 products, 540 variants, 60 orders.' AS result;
END^^
DELIMITER ;
CALL soleva_seed_all();
DROP PROCEDURE soleva_seed_all;
