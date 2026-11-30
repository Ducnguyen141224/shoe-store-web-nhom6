SOLEVA - Sơ đồ nghiệp vụ V2

File VPP chứa hai sơ đồ chỉnh sửa được:
1. 19 lớp nghiệp vụ (có CheckoutCart lưu trong HttpSession).
2. ERD gồm 19 bảng, hiển thị các cột nghiệp vụ chính, kiểu dữ liệu, khóa chính và khóa ngoại.

Các ô được căn đều theo hàng/cột. Quan hệ lân cận đi thẳng; các quan hệ còn lại chỉ bẻ góc vuông khi cần tránh ô khác. Không có đường chéo hoặc đoạn bậc thang ngắn. Nét ngắt tại chỗ giao nhau không có nghĩa là nối quan hệ.

Không vẽ OTP, OAuth, log, hàng đợi email, bảng AI và các khóa kỹ thuật. Các FK người duyệt/xử lý được lược để tránh rối.
Sơ đồ lớp thể hiện cả quan hệ ánh xạ đối tượng và tham chiếu bằng ID theo nghiệp vụ.
Nguồn: core/entity, core/model/CheckoutCart.java và backend/database/01_soleva_schema.sql.
Tạo bằng Open API Visual Paradigm CE 17.2, giữ watermark Community Edition.
