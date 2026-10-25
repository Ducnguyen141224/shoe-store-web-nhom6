# Hợp nhất cục bộ các nhánh — 25/10/2026

Nhánh làm việc: `codex/tich-hop-nhom-20261025`. Không push và không merge vào `main`.

| Nhánh nguồn | Commit đã tích hợp | Phần chính |
|---|---|---|
| Duc | 242b0e0 | Checkout, báo giá, đơn hàng, giao diện đơn |
| Nguyên | 0be3ce0 | Catalog, danh mục, biến thể, ảnh, đánh giá, nội dung |
| vannam | 4805ab2 | Tài khoản, phân quyền, OTP, OAuth, khách hàng, email |
| thanhvu | cac3e6a | Tồn kho, thanh toán, hoàn tiền, thống kê, CSV/PDF |
| onhnam | 484bcfe | Thao tác giỏ, voucher, wishlist, liên hệ, newsletter |

`main` tại máy vẫn ở `242b0e0` như trước tác vụ. `origin/main` vẫn ở `f64c8ac`. Một merge commit cục bộ giữ đủ các parent nguồn, kèm phần giải quyết xung đột; không squash hoặc sửa lịch sử nhánh nguồn. File `backend/ORDER_HANDOFF.md` có sẵn ở trạng thái untracked trước khi merge được giữ nguyên và không đưa vào commit tích hợp.

## Cách giải quyết phần trùng

- Dùng một `SecurityConfig` của tài khoản, một `AccountPrincipal` có cả `UserIdPrincipal` và `CatalogCustomerPrincipal`. Giữ endpoint login JSON, cookie Session và CSRF của Văn Nam.
- Dùng entity Product/ProductVariant của catalog, UserAccount của tài khoản, Order/OrderItem của đơn hàng. Mapper, repository và báo cáo của các bạn khác đã được ghép với các entity này.
- Giỏ hàng và các thao tác từng dòng/coupon dùng chung `soleva.checkout.cart` và cùng version với checkout. Không để hai giỏ độc lập xử lý cùng endpoint.
- Giữ xử lý tạo đơn, transaction và idempotency của Đức. Wishlist/voucher/liên hệ/newsletter được ghép với schema MariaDB chung.
- Thanh toán dùng `UNPAID`, `PAID`, `CANCELLED`, `REFUND_PENDING`, `REFUNDED` để khớp dữ liệu và luồng đơn hàng. Email worker nhận thêm template của đơn hàng và engagement.
- API kho, thanh toán và báo cáo nằm dưới `/api/v1/inventory`, `/api/v1/payments`, `/api/v1/reports`; yêu cầu ADMIN. Các HTTP client frontend dùng cùng base URL, cookie và CSRF. Màn quản lý đơn có xuất CSV và tải PDF theo đúng ID đơn.
- Các triển khai/schema/test cũ bị thay thế được chuyển vào `backend/reference/pre-integration/` để đối chiếu. Thư mục này không nằm trong source/resource/test chạy bởi Maven. Các bản gốc cũng còn trong lịch sử nhánh nguồn.

## Chạy với database của nhóm

Database thật trên máy chưa bị thay đổi. `ddl-auto=validate`; Flyway mặc định vẫn tắt.

1. Đặt `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` trong môi trường chạy backend. URL phải chỉ tới schema MariaDB của bạn.
2. Nếu đã có database từ bootstrap, cần kiểm tra và áp dụng phần bổ sung trong `backend/src/main/resources/db/migration/V3__integrate_team_modules.sql` trước khi chạy bản tích hợp. Migration này bổ sung version/metadata catalog và expiry newsletter, không xóa dữ liệu. Nếu quản lý bằng Flyway, baseline schema đã import ở version 1 rồi áp dụng V2/V3; không tự baseline database chưa kiểm tra.
3. Database mới hoàn toàn: V1 là schema chung từ bootstrap, V2 chuẩn hóa khóa request, V3 thêm trường cho các module. Không chạy bootstrap lên schema đã có bảng. Không dùng các migration trùng V1 của từng nhánh nằm trong `reference`.
4. Trong `backend/`: `mvn verify`, `mvn spring-boot:run` (hoặc Maven đi kèm IntelliJ). Java 21.
5. Trong `frontend/`: `npm run dev`. Base API mặc định `/api/v1`; proxy mặc định `http://localhost:8080`. Có thể đặt `API_PROXY_TARGET` hoặc `BACKEND_PROXY_URL`. `VITE_API_URL` phải là base có `/api/v1` khi đặt khác mặc định.
6. Tài khoản website phải có trong database, role và mật khẩu BCrypt đúng. Cấu hình SMTP/OAuth/QR theo module tương ứng trước khi dùng dịch vụ thật.

Các hướng dẫn H2/SQL Server, login cũ và schema trong phần tham chiếu không còn là cấu hình chạy bản tích hợp này. Chưa đưa dữ liệu đăng nhập hoặc mật khẩu database vào commit.

## Xác minh

- Maven `verify`: **209 test được phát hiện; 116 qua, 93 bỏ qua theo điều kiện môi trường, 0 lỗi/thất bại**. Nhóm test tích hợp catalog cần bộ biến `CATEGORY_TEST_DB_*` riêng nên chưa chạy trong lượt này.
- 18 test tích hợp đơn hàng chạy trên MariaDB 10.6.28 tạm; gồm transaction/rollback, đồng thời, quyền HTTP/CSRF, login thật, refund và các test chéo voucher → quote, payment → order/refund, giỏ từng dòng → checkout.
- Frontend `typecheck`, production build và ESLint toàn frontend đều qua.
- Executable JAR đã khởi động Tomcat thành công bằng Java 21 với database kiểm thử riêng. Database cá nhân không được dùng cho các bài test xóa dữ liệu.

Đây là bản merge và xử lý tích hợp giữa các nhánh hiện có, không phải xác nhận mọi tính năng của toàn hệ thống đã nghiệm thu. SMTP/OAuth/chuyển khoản thật chưa được kiểm thử bằng tài khoản dịch vụ; các trang catalog/admin còn dùng dữ liệu mẫu trong nhánh nguồn vẫn cần nối API theo phần việc của nhóm.
