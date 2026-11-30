SOLEVA - Sơ đồ nghiệp vụ

File VPP chứa hai sơ đồ chỉnh sửa được:
1. 19 lớp nghiệp vụ (có CheckoutCart lưu trong HttpSession).
2. 19 bảng nghiệp vụ chính trong schema MariaDB V1..V9.

Chỉ hiển thị thuộc tính và quan hệ chính. Không vẽ OTP, OAuth, log, hàng đợi email, bảng AI và các khóa kỹ thuật. Các FK người duyệt/xử lý không được đưa vào hình để tránh rối.

Sơ đồ lớp thể hiện cả quan hệ ánh xạ đối tượng và tham chiếu bằng ID theo nghiệp vụ; không khẳng định tất cả quan hệ đều là @ManyToOne.
Nguồn: backend/src/main/java/iuh/fit/soleva/core/entity, core/model/CheckoutCart.java và backend/database/01_soleva_schema.sql.
Tạo và xuất ảnh bằng Open API của Visual Paradigm CE 17.2. Giữ nguyên watermark Community Edition.
