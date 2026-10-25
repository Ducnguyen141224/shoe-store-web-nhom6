CREATE TABLE product_reviews (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    order_item_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    rating INT NOT NULL,
    content VARCHAR(2000) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_review_order_item UNIQUE (order_item_id),
    CONSTRAINT fk_review_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE RESTRICT,
    CONSTRAINT ck_review_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT ck_review_customer CHECK (customer_id > 0),
    INDEX ix_review_product (product_id, created_at, id)
);
-- Không tạo bảng đơn hàng thuộc phần việc của thành viên khác.
-- order_item_id được adapter kiểm tra từ đơn thật trong cùng transaction.
CREATE TABLE content_pages (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    version BIGINT NOT NULL DEFAULT 0,
    slug VARCHAR(80) NOT NULL UNIQUE,
    title VARCHAR(200) NOT NULL,
    body MEDIUMTEXT NOT NULL,
    published BOOLEAN NOT NULL DEFAULT FALSE
);
