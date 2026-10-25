-- Mở rộng kích thước theo DTO; DRAFT được phép thiếu giới tính/giá.
-- validatePublish vẫn bắt buộc dữ liệu đầy đủ trước khi ACTIVE.
ALTER TABLE categories
    MODIFY code VARCHAR(64) NOT NULL,
    MODIFY slug VARCHAR(180) NOT NULL,
    MODIFY name VARCHAR(160) NOT NULL,
    MODIFY description VARCHAR(2000) NULL;
ALTER TABLE sizes MODIFY code VARCHAR(32) NOT NULL, MODIFY label VARCHAR(32) NOT NULL;
ALTER TABLE products
    MODIFY code VARCHAR(64) NOT NULL,
    MODIFY name VARCHAR(200) NOT NULL,
    MODIFY material VARCHAR(1000) NULL,
    MODIFY gender VARCHAR(16) NULL DEFAULT 'UNISEX',
    MODIFY price DECIMAL(19,0) NULL;
ALTER TABLE content_pages MODIFY title VARCHAR(200) NOT NULL;
