# API tài khoản và email

Phạm vi này thực hiện các đầu việc A01–A08 của Nguyễn Văn Nam trong `PHAN_CONG_NHOM_6.md`. Base path là `/api/v1`. JSON ID là chuỗi; tiền là chuỗi số nguyên VND. API lỗi trả Problem Detail với `code`, `detail`, `traceId` và `fieldErrors` khi dữ liệu đầu vào sai.

## Chạy local

1. Tạo MariaDB và import `backend/soleva_mariadb.sql` **một lần vào database trống**. Bootstrap đã có bảng OTP. Nếu đã import schema trước khi thêm xác thực OTP, chạy riêng `backend/scripts/add-registration-challenges.sql` trong HeidiSQL; không import lại toàn bộ schema. `ddl-auto=validate` kiểm tra mapping; Flyway chưa chạy khi chưa có baseline thống nhất.
2. Đặt `DB_PASSWORD` cùng `DB_URL` và `DB_USERNAME` nếu khác mặc định trong `application.properties`; chạy `mvn verify`, sau đó `mvn spring-boot:run` trong `backend/`.
3. Sao chép `frontend/.env.example` thành `frontend/.env.local`, chạy `npm ci` và `npm run dev` trong `frontend/`. `VITE_API_URL=/api/v1` dùng Vite proxy với `API_PROXY_TARGET`. Nếu tách origin, đặt `APP_ALLOWED_ORIGINS` là danh sách origin giao diện được phép.

Mỗi request thay đổi dữ liệu cần lấy `GET /auth/csrf` trước và gửi token trong header `X-CSRF-TOKEN`; browser phải gửi cookie Session (`credentials: include`). Login đổi Session ID nhưng giữ thuộc tính Session như giỏ. Logout hủy Session; đổi/reset mật khẩu, đổi email hoặc khóa tài khoản tăng `security_version` để phiên cũ bị thu hồi. Frontend dọn cache cá nhân và giỏ khi đăng xuất hoặc tài khoản buộc đăng nhập lại.

## Endpoint

| Method | Path | Quyền | Mục đích |
|---|---|---|---|
| GET | `/auth/csrf` | Công khai | Lấy CSRF token |
| POST | `/auth/register` | Công khai | Lưu đăng ký tạm và gửi OTP; chưa tạo CUSTOMER |
| POST | `/auth/register/verify` | Công khai | Kiểm tra email + OTP, tạo CUSTOMER rồi xếp email chào mừng |
| POST | `/auth/register/resend` | Công khai | Gửi lại OTP sau 60 giây |
| GET | `/auth/social-providers` | Công khai | Danh sách Google đã cấu hình và URL bắt đầu OAuth |
| POST | `/auth/login` | Công khai | Đăng nhập Session, đổi Session ID |
| POST | `/auth/logout` | Đã đăng nhập | Hủy Session |
| GET | `/auth/me` | Đã đăng nhập | Thông tin tài khoản hiện tại, gồm `hasPassword` |
| POST | `/auth/forgot-password` | Công khai | Yêu cầu email reset, phản hồi chung |
| POST | `/auth/reset-password` | Công khai | Đặt mật khẩu qua token |
| POST | `/auth/accept-invitation` | Công khai | Đặt mật khẩu và kích hoạt lời mời |
| GET, PATCH | `/me` | Đã đăng nhập | Xem/sửa hồ sơ |
| GET | `/me/social-links` | Đã đăng nhập | Xem các nhà cung cấp đã liên kết |
| POST | `/me/social-links/{provider}` | Đã đăng nhập | Bắt đầu liên kết Google với tài khoản hiện tại |
| POST | `/me/password` | Đã đăng nhập | Đổi mật khẩu; yêu cầu mật khẩu cũ |
| POST | `/me/email-change` | Đã đăng nhập | Gửi xác nhận đến email mới |
| POST | `/me/email-change/confirm` | Đã đăng nhập | Xác nhận email bằng token, cùng tài khoản |
| GET, POST | `/admin/customers` | ADMIN | Tìm/lọc khách và mời khách |
| GET, PATCH, DELETE | `/admin/customers/{id}` | ADMIN | Xem/sửa/xóa khách; chặn xóa nếu có bất kỳ đơn nào |
| PATCH | `/admin/customers/{id}/status` | ADMIN | Khóa/mở tài khoản |
| POST | `/admin/customers/{id}/password-reset` | ADMIN | Gửi yêu cầu reset |
| GET | `/admin/email-deliveries` | ADMIN | Xem trạng thái outbox, không lộ payload/token |
| POST | `/admin/email-deliveries/{id}/retry` | ADMIN | Gửi lại email FAILED |

Đăng nhập sai giới hạn **5 lần trong 15 phút**; yêu cầu khôi phục giới hạn **3 lần trong một giờ**, theo email đã chuẩn hóa. Cơ chế hiện lưu trong bộ nhớ từng tiến trình; nếu chạy nhiều backend instance cần chuyển sang kho chia sẻ. Mật khẩu tối thiểu 8 ký tự. Token reset hết hạn sau 30 phút, xác nhận đổi email sau 24 giờ và lời mời sau 72 giờ; token lưu SHA-256 và chỉ dùng một lần. Tổng chi tiêu khách hàng cộng `orders.total_amount` của đơn `COMPLETED` có thanh toán `PAID`; `payments.order_id` là duy nhất trong schema.

Đăng ký bằng email cần OTP 6 số, hiệu lực 10 phút, tối đa 5 lần nhập sai. Chỉ tạo tài khoản sau khi xác thực đúng. Có thể gửi lại sau 60 giây, tối đa 5 lần gửi trong một giờ cho cùng yêu cầu đăng ký. Mã được mã hóa trong `registration_challenges`, mật khẩu chỉ lưu dạng BCrypt; xác thực xong thì xóa yêu cầu tạm. Gửi mã cần SMTP đang hoạt động, nếu thiếu cấu hình thì API trả 503 và không tạo tài khoản.

Thông tin đăng ký gồm họ tên, email, số điện thoại, mật khẩu và xác nhận mật khẩu. Không yêu cầu địa chỉ khi đăng ký. Khách hàng có thể bổ sung địa chỉ trong hồ sơ tài khoản; địa chỉ giao hàng bắt buộc phải được cung cấp hoặc xác nhận khi đặt hàng.

## Email và tích hợp còn chờ cấu hình

Email chào mừng và xác nhận đơn được ghi vào `email_outbox` trong cùng transaction với dữ liệu nghiệp vụ. Dịch vụ đơn hàng do thành viên phụ trách cần gọi `NotificationService.queueOrderConfirmation` sau khi lưu đơn, trước khi commit. SMTP lỗi chỉ chuyển outbox sang retry/FAILED; không rollback tài khoản hoặc đơn đã commit.

Worker chỉ chạy khi `MAIL_ENABLED=true`. Cần đặt `SMTP_HOST`, `SMTP_FROM`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `APP_FRONTEND_URL` và `MAIL_TOKEN_KEY` (khóa AES 32 byte mã hóa Base64). Có thể ghi đè `SMTP_PORT`, `SMTP_AUTH`, `SMTP_STARTTLS`, `MAIL_POLL_MS`. OTP đăng ký được gửi ngay trong request để chỉ trả thành công sau khi SMTP nhận email; email chào mừng và email tác vụ vẫn qua outbox. Nếu thiếu cấu hình, endpoint phát OTP/reset/lời mời/đổi email trả 503. Không đưa secret vào source hay chat. Mỗi thành viên cần kiểm tra lại cấu hình SMTP trên máy mình.

OAuth Google dùng Spring Security và bảng `external_identities`. Khi chưa có Client ID/Secret, `OAUTH_ENABLED=false` và nút Google ở trạng thái chưa khả dụng. Sau khi cấu hình, callback local là `http://localhost:8080/login/oauth2/code/google`. Tài khoản mới được tạo với số điện thoại để trống; nếu email trùng tài khoản SOLEVA đã có, người dùng phải đăng nhập bằng mật khẩu rồi liên kết trong trang tài khoản. Không tự liên kết chỉ theo email. LinkedIn/X chưa triển khai. API sản phẩm, giỏ, đơn hàng của nhóm còn chưa triển khai trong backend; các trang tương ứng ở frontend vẫn dùng dữ liệu mẫu. Khi backend khởi động với MariaDB của nhóm, Hibernate kiểm tra mapping với schema hiện có qua `ddl-auto=validate`.

Tài khoản mới tạo qua Google có `password_hash` rỗng và `hasPassword=false`. Trang tài khoản hiển thị **Tạo mật khẩu**, gửi liên kết một lần đến email của tài khoản qua luồng `/auth/forgot-password` và `/auth/reset-password` (30 phút, tối đa 3 yêu cầu/giờ). Sau khi đặt mật khẩu, các phiên cũ bị thu hồi; người dùng đăng nhập lại bằng Google hoặc email và mật khẩu SOLEVA. Mật khẩu Google không bị thay đổi. Khi `hasPassword=true`, trang tài khoản hiển thị form **Đổi mật khẩu** như trước.

Schema chỉ tạo hai vai trò `CUSTOMER` và `ADMIN`, không seed tài khoản quản trị hay mật khẩu. Script `backend/scripts/create-admins.ps1` tạo thủ công đúng hai tài khoản Admin với email và tên hiển thị do từng thành viên truyền bằng `-AdminEmails` và `-AdminNames`. Sau khi MariaDB hoạt động và import schema, build JAR bằng `mvn package` trong `backend/`, rồi chạy script từ PowerShell trong `backend/`. Nếu chưa có `DB_PASSWORD` trong môi trường, script hỏi mật khẩu MariaDB bằng ô nhập ẩn; sau đó hỏi mật khẩu và xác nhận của từng Admin. Mật khẩu Admin chỉ được đưa cho tiến trình khởi tạo qua biến môi trường tạm thời, được BCrypt hash trước khi lưu. Nếu tài khoản đầu đã tạo nhưng tài khoản hai thất bại, chạy lại cùng tham số và thêm `-SecondOnly`. Mỗi lần chạy chỉ được tạo account mới; email đã tồn tại sẽ bị từ chối, không nâng quyền account cũ.
