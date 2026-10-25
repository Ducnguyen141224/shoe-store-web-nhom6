-- Cập nhật bổ sung cho schema SOLEVA đã có. Không xóa bảng hoặc dữ liệu.
-- Chạy sau bản schema tích hợp V3; không nhập lại bản full vào database đã có.
SET NAMES utf8mb4;
-- Khởi tạo khung trang; nhóm tự biên tập và công bố nội dung đúng chính sách.
INSERT IGNORE INTO content_pages(slug,title,body,published) VALUES
('about','Giới thiệu SOLEVA','Nhóm bổ sung thông tin giới thiệu cửa hàng trước khi công bố.',0),
('size-guide','Hướng dẫn chọn size','Nhóm bổ sung bảng kích cỡ theo sản phẩm trước khi công bố.',0),
('shipping','Chính sách giao hàng','Nhóm xác nhận phạm vi giao hàng, phí và thời gian dự kiến trước khi công bố.',0),
('returns','Chính sách đổi trả','Nhóm xác nhận điều kiện, thời hạn và quy trình đổi trả trước khi công bố.',0),
('privacy','Chính sách bảo mật','Nhóm xác nhận cách xử lý thông tin khách hàng trước khi công bố.',0),
('terms','Điều khoản mua hàng','Nhóm xác nhận điều khoản mua hàng trước khi công bố.',0);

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
