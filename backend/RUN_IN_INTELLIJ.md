# Chạy backend trên IntelliJ IDEA với JDK 21

## 1. Chạy ngay trên máy

1. Mở `backend/pom.xml` bằng IntelliJ, chọn **Open as Project** hoặc **Add as Maven Project**.
2. Chọn **Project SDK = JDK 21**, Language level = 21. Trong **Settings → Build Tools → Maven**, chọn Maven Wrapper và JDK 21 cho Importer/Runner.
3. Bấm **Reload All Maven Projects**. Lần đầu cần Internet để tải dependency.
4. Mở `src/main/java/iuh/fit/soleva/SolevaApplication.java`, chạy `main()`.
5. Trong **Run → Edit Configurations**, đặt **Working directory** bằng đường dẫn tuyệt đối đến thư mục `backend` (không phải `backend/src/main`).
6. Mở `http://localhost:8080/api/v1/health`, kết quả `{"status":"UP"}`.

Không cần bật SQL Server cho profile mặc định `local`. H2 lưu dữ liệu thật của lần chạy thử tại `backend/target/local-db/`; không phải mock API. `mvn clean` xóa `target`, bao gồm dữ liệu local, nên không dùng thư mục này để lưu dữ liệu cần giữ lâu dài. Restart backend giữ dữ liệu H2 nhưng giỏ Session trong RAM sẽ mất. Session timeout là 30 phút không hoạt động.

Dữ liệu mẫu local gồm Vector Run 01 và Court Form 04, biến thể còn/hết hàng, coupon `SOLEVA10` giảm 10%, trần 200.000 VND, đơn từ 500.000 VND, mỗi khách 1 lượt. Coupon hết hạn vào 01/01/2030 UTC. Seed chạy một lần bằng Flyway, không reset tồn mỗi lần khởi động. Không có mật khẩu admin mặc định.

Chạy test trong IntelliJ: nhấp phải `src/test/java` → **Run All Tests**; hoặc Maven → Lifecycle → test. `SessionCartDemo.main()` cũ vẫn chạy được nhưng chỉ kiểm tra model.

## 2. Chạy thử toàn luồng qua HTTP

Khi app đang chạy, mở Terminal của IntelliJ, chuyển vào `backend/`:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\smoke-test.ps1
```

Script tạo tài khoản mới, thêm biến thể còn hàng, thêm wishlist Guest, login giữ giỏ/gộp wishlist, áp mã, lấy báo giá, tạo đơn COD, retry cùng key và kiểm tra giỏ được xóa. Mỗi lần chạy thành công tạo một đơn thật và trừ một đơn vị tồn trong DB local. Khi seed hết tồn, thêm tồn qua API Admin.

Có thể dùng `api.http` nếu bản IntelliJ hỗ trợ HTTP Client; cung cấp biến `email`, `password`, `orderRequestKey` riêng. File này dành cho local seed mới, ID/version phải được điều chỉnh theo kết quả GET nếu đã chạy trước đó.

Có thể đổi API/mã bằng tham số:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\smoke-test.ps1 -ApiBaseUrl http://localhost:8080/api/v1 -CouponCode SOLEVA10
```

## 3. Tạo admin để thử API quản trị

Trong Run Configuration → **Environment variables**, tự đặt:

```text
BOOTSTRAP_ADMIN_EMAIL=<email admin của bạn>
BOOTSTRAP_ADMIN_PASSWORD=<mật khẩu riêng dài ít nhất 12 ký tự, tối đa 72 byte UTF-8>
```

Chạy app một lần để tạo admin rồi gỡ hai biến trên. Nếu email đã có, bootstrap không thay mật khẩu hay nâng quyền tài khoản đó. Dùng email mới nếu cần tạo admin mới.

Đăng nhập bằng `POST /api/v1/auth/login`, Content-Type `application/x-www-form-urlencoded`, trường `email`, `password`. API này dùng form Spring Security, không nhận JSON. Các API nghiệp vụ khác nhận JSON.

## 4. Cookie và CSRF

- Lấy `GET /api/v1/auth/csrf`; giữ cookie `JSESSIONID` và giá trị `token`, `headerName`.
- Mọi request POST/PUT/PATCH/DELETE, kể cả Guest, gửi token trong header do endpoint trả về.
- Sau login/logout phải lấy token mới. Login đổi Session ID và giữ nội dung giỏ.
- Logout hủy Session, giỏ Guest và cache cá nhân phía client cần được tải lại.
- Frontend dùng `credentials: "include"`; CORS chỉ cho `FRONTEND_ORIGIN` (mặc định `http://localhost:5173`).
- Không tự retry mutation không rõ kết quả. Retry tạo đơn phải dùng đúng `Idempotency-Key` và cùng payload.

## 5. API đã hiện thực

Prefix chung `/api/v1`. ID và tiền trả dưới dạng chuỗi; version/số lượng là số nguyên.

| API | Quyền / hành vi |
| --- | --- |
| GET `/health`, `/auth/csrf` | Public |
| POST `/auth/register` | `{fullName,email,password}`, chỉ tạo CUSTOMER |
| POST `/auth/login`, `/auth/logout`; GET `/auth/me` | Cookie Session, CSRF |
| GET `/products?page=0&size=20`, `/products/{id}`, `/products/slug/{slug}` | Catalog và variantId thật |
| POST `/admin/products`; PUT `/admin/products/{id}` | Admin, `ProductRequest` |
| POST `/admin/variants`; PUT `/admin/variants/{id}` | Admin, tồn theo variant, version |
| GET `/cart` | Guest/Customer, đọc lại giá/trạng thái/tồn và tổng |
| PUT `/cart/items/{variantId}` | `{quantity,expectedCartVersion}`, số lượng tuyệt đối; thêm mới hoặc sửa |
| DELETE `/cart/items/{variantId}?expectedCartVersion=...` | Xóa dòng |
| DELETE `/cart?expectedCartVersion=...` | Xóa giỏ và coupon |
| PUT `/cart/coupon` | `{code,expectedCartVersion}`, chuẩn hóa mã |
| DELETE `/cart/coupon?expectedCartVersion=...` | Bỏ mã |
| POST `/checkout/quote` | Cần login, trả cart + quoteToken có hạn 10 phút |
| POST `/orders` | Cần login, header `Idempotency-Key`; JSON bên dưới |
| GET `/me/orders`, `/me/orders/{id}` | Chỉ đơn của tài khoản hiện tại |
| GET/PUT/DELETE `/wishlist[/{productId}]` | Guest lưu Session; login gộp vào SQL |
| GET/PUT/DELETE `/me/wishlist[/{productId}]` | Wishlist tài khoản, cần login |
| GET/POST `/admin/coupons`; PUT `/admin/coupons/{id}` | Admin, thời hạn/giảm/hạn mức/version |
| POST `/newsletter/subscriptions` | `{email,consent:true}`, chống trùng email chuẩn hóa |
| POST `/newsletter/confirm`, `/newsletter/unsubscribe` | `{token}`, token có hash, dùng một lần |
| GET `/newsletter/confirm?token=...`, `/newsletter/unsubscribe?token=...` | Trang xác nhận: GET không thay trạng thái; người dùng bấm POST |
| POST `/contact-messages` | `{fullName,email,subject,message}` |
| GET `/admin/contact-messages`; PATCH `/admin/contact-messages/{id}` | Admin; cập nhật `{status:"IN_PROGRESS"}` hoặc NEW/RESOLVED |
| GET `/dev/mail` | Chỉ profile local và ADMIN; xem 20 mail mới nhất để thử token khi chưa có SMTP |

Payload tạo đơn:

```json
{
  "quoteToken": "<token từ /checkout/quote>",
  "recipient": "Nguyễn Văn A",
  "phone": "0901234567",
  "address": "Địa chỉ nhận hàng",
  "paymentMethod": "COD"
}
```

PUT item gửi số lượng tuyệt đối. Khi người dùng bấm thêm cùng variant, frontend đọc quantity hiện tại rồi gửi quantity mong muốn; không gửi giá, product object hay tổng tiền. Quantity API 1–999, tối đa 100 dòng giỏ và 100 sản phẩm wishlist.

Giỏ và checkout gọi cùng `PricingService`: phí 30.000 VND, miễn phí từ subtotal 1.500.000 VND trước giảm. Coupon chỉ giảm tiền hàng, không vượt subtotal, VND làm tròn HALF_UP. Báo giá ràng buộc user, cart identity/version, dòng hàng, tồn/giá và tổng. Server luôn kiểm tra lại trong transaction đặt hàng.

Đơn COD lưu snapshot, trừ tồn và ghi redemption/outbox trong cùng transaction. Chỉ xóa giỏ sau commit. Retry cùng key và payload trả đơn cũ, không xóa mặt hàng mới thêm. Chỉ hỗ trợ COD ở luồng này; không tự xác nhận PAID.

Mã lỗi chính: 400 `VALIDATION_ERROR`/`INVALID_REQUEST`, 401 `AUTH_REQUIRED`, 403 `ACCESS_DENIED`, 409 `CART_VERSION_CONFLICT`/`QUOTE_CHANGED`/`QUOTE_EXPIRED`/`IDEMPOTENCY_CONFLICT`, 422 `INSUFFICIENT_STOCK`/`COUPON_*`, 429 `RATE_LIMIT`. Khi 409, tải lại giỏ/báo giá và yêu cầu người dùng xác nhận.

## 6. SQL Server

Tạo database riêng rỗng trước, đặt trong Run Configuration:

```text
SPRING_PROFILES_ACTIVE=sqlserver
DB_URL=jdbc:sqlserver://localhost:1433;databaseName=soleva;encrypt=true;trustServerCertificate=true
DB_USERNAME=<tài khoản SQL Server>
DB_PASSWORD=<mật khẩu>
QUOTE_SECRET=<chuỗi bí mật ngẫu nhiên dài tối thiểu 32 ký tự>
```

`trustServerCertificate=true` chỉ dùng khi phát triển với chứng chỉ tự ký. Môi trường triển khai dùng chứng chỉ hợp lệ, `COOKIE_SECURE=true` và frontend/API qua HTTPS. Không commit mật khẩu. Flyway chạy các migration chung và V2 dành riêng SQL Server; Hibernate chỉ validate, không tự sửa schema. Không có bảng cart/cart_items.

Không bật đồng thời local và sqlserver. Catalog/tài khoản/coupon ở profile SQL Server phải được tạo qua API Admin hoặc migration của nhóm. Luồng catalog ở đây là nền tảng tối thiểu để thử cart, chưa thay toàn bộ phân công CRUD danh mục/ảnh/filter của Nguyên; đơn COD chưa bao gồm vòng đời sửa/hủy/QR của Đức và Thành.

Chạy cùng bộ API test trên SQL Server test độc lập bằng cách cung cấp `TEST_DB_URL`, `TEST_DB_USERNAME`, `TEST_DB_PASSWORD` rồi chạy `SqlServerStoreApiTest`. Test tạo fixture/đơn trong DB chỉ định; không xóa/reset schema. Khi không có `TEST_DB_URL`, suite này được skip. Kết quả H2 không chứng minh hành vi khóa/collation/SQL Server.

## 7. Newsletter và mail

Mặc định `MAIL_ENABLED=false`: mail được lưu vào outbox, không gửi ra Internet. Admin local xem `/api/v1/dev/mail`, mở link xác nhận và bấm nút; có thể kiểm tra confirm/unsubscribe hoàn chỉnh mà chưa có SMTP.

Gửi mail thật: đặt `MAIL_ENABLED=true`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_AUTH`, `SMTP_STARTTLS`, `MAIL_FROM`, `PUBLIC_URL`. Worker retry tối đa 5 lần với backoff; SMTP lỗi không rollback tài khoản/đơn đã commit. Nội dung outbox có token chờ gửi, chỉ admin local được xem preview; không log token. SMTP có cơ chế gửi ít nhất một lần, nên có khả năng nhận lại mail nếu process dừng sau khi SMTP nhận nhưng trước khi cập nhật SENT.

Throttle public form/login theo IP, 20 lần/phút/endpoint, lưu RAM một instance. Khi triển khai nhiều instance cần thay bằng kho dùng chung. Không tin header proxy do client tự gửi.

## 8. Phạm vi bàn giao và điểm tích hợp

- `SessionCart` chỉ giữ variantId/quantity/version/coupon; `CartSessionService` là cầu nối HttpSession.
- `CatalogService`/`ProductVariantRepository` cung cấp dữ liệu sản phẩm; `PricingService` là nguồn tính tổng duy nhất.
- `OrderService` khóa user → variant theo ID → product theo ID → coupon. Người mở rộng các transaction kho/đơn nên dùng cùng thứ tự khóa.
- `CouponRedemption` được ghi ngay trong transaction tạo đơn; không tăng lượt chỉ vì bấm áp mã ở giỏ.
- `WishlistService` gộp Guest khi login; unique user-product chống trùng.
- Migration shared là nền tảng mới trong repo; nhóm cần tiếp tục migration kế tiếp, không sửa migration đã áp dụng trên database dùng chung.
- Chưa nối React trong đợt backend này: CartProvider, form login, coupon, checkout và wishlist phía frontend còn dùng dữ liệu/state demo. Dùng API/script để kiểm tra backend; không coi giao diện demo là đã mua hàng thật.
- Trên nhánh `onhnam`, giao diện nằm ở thư mục gốc (`src/`, `public/`, `package.json`), chạy npm tại thư mục gốc. Các tài liệu BACKEND_PLAN.md và PHAN_CONG_NHOM_6.md được quản lý trên nhánh `main` và là kế hoạch toàn nhóm. Backend này chưa thay thế mọi chức năng của các thành viên khác.

Spring Boot 3.5 tương thích Java 21: https://docs.spring.io/spring-boot/3.5/system-requirements.html
