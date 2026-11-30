# SOLEVA — Website bán giày dép

SOLEVA gồm cửa hàng trực tuyến, khu vực quản trị và trợ lý AI tư vấn giày. Frontend gọi REST API của backend; không truy cập database trực tiếp.

## Công nghệ

| Phần | Công nghệ |
| --- | --- |
| Frontend | React, TypeScript, Vite, React Router, Tailwind CSS, shadcn/ui, TanStack Query, React Hook Form, Zod |
| Backend | Java 21, Spring Boot 3.5.16, Spring Security, Spring Data JPA/Hibernate, JdbcTemplate |
| Dữ liệu | MariaDB cho nghiệp vụ, tracking và vector; MongoDB cho lịch sử chatbot |
| AI | Spring AI, model chat qua API tương thích OpenAI, Gemini embedding gọi trực tiếp |
| Kiểm thử | JUnit, Mockito, MockMvc, integration test MariaDB/MongoDB và test adapter frontend |

## Chức năng hiện có

- **Cửa hàng:** danh mục, tìm kiếm/lọc, chi tiết sản phẩm, ảnh theo màu, chọn size, yêu thích và đánh giá.
- **Tài khoản:** đăng ký bằng OTP email, đăng nhập/đăng xuất, hồ sơ, đổi/đặt lại mật khẩu; Google OAuth khi đã cấu hình.
- **Mua hàng:** giỏ Guest trong Session và giỏ tài khoản trong MariaDB; checkout, mã giảm giá, ưu đãi theo đợt, COD, lịch sử đơn và mua lại. Đăng nhập gộp giỏ Guest vào giỏ tài khoản: cộng số lượng cùng biến thể, giữ các biến thể khác và không cộng lại khi đăng nhập lần nữa. Giá và kho được kiểm tra lại khi đặt đơn.
- **Quản trị:** sản phẩm, biến thể, ảnh, danh mục, kho, khách hàng, nhân viên, khuyến mãi, nội dung, liên hệ, đánh giá và thống kê.
- **Hậu mãi:** khách hủy ngay đơn chưa duyệt; đơn đã xác nhận cần duyệt yêu cầu hủy. Hỗ trợ đổi hàng, trả từng phần, xử lý hoàn tiền và lịch sử thao tác.
- **Trợ lý Sole:** tư vấn trong phạm vi cửa hàng, tìm bằng ngôn ngữ tự nhiên/ảnh, gợi ý theo tracking, so sánh, phối giày theo outfit, đề xuất thêm giỏ và chuẩn bị đơn hàng. Tạo đơn thật cần khách xác nhận trên form.
- **Lịch sử AI:** nhiều cuộc trò chuyện theo tài khoản, mở lại phiên cũ, tải thêm tin và xác nhận xóa. MongoDB giữ toàn bộ tin; ngữ cảnh model dùng tối đa 20 tin gần nhất với giới hạn kích thước riêng.

QR chỉ hiện khi đã cấu hình tài khoản nhận tiền; xác nhận thanh toán theo luồng đối soát quản trị, không mặc định có webhook ngân hàng tự xác nhận. Xem [thiết lập thanh toán](docs/backend/PAYMENT_SETUP.md).

## Phân chia dữ liệu

| Nơi lưu | Nội dung |
| --- | --- |
| MariaDB | Tài khoản, catalog, giá/tồn, giỏ tài khoản, đơn hàng, thanh toán/hoàn tiền, hậu mãi, nội dung, tracking, vector, đơn nháp và bộ nhớ làm việc của chatbot |
| MongoDB `soleva_chat` | `chat_conversations`, `chat_messages`: thông tin cuộc trò chuyện và toàn bộ tin nhắn/kết quả AI, không có TTL |
| HttpSession | Phiên đăng nhập, giỏ Guest và dữ liệu báo giá theo phiên |
| `backend/uploads/catalog/` | File ảnh; metadata và khóa ảnh nằm trong database |

Model chat và Gemini embedding có cấu hình riêng. Vector lưu trong MariaDB Vector; giá, màu/size và tồn kho luôn đọc lại từ dữ liệu nghiệp vụ. Tracking ghi nhận xem sản phẩm, thêm giỏ và nhấn sản phẩm gợi ý của tài khoản đã đăng nhập; yêu cầu hiện tại của khách được ưu tiên khi tư vấn.

Đồng bộ catalog AI chạy nền khi RAG và worker được bật. Nút đồng bộ trong admin xếp hàng đồng bộ lại toàn bộ. Lịch sử chat được xuất qua outbox MariaDB để thử lại khi MongoDB mất kết nối. API assistant chỉ cho CUSTOMER/ADMIN; STAFF được phân quyền vận hành đơn hàng và hậu mãi.

## Yêu cầu môi trường

- JDK 21; Maven Wrapper đã có trong `backend/`, không bắt buộc cài Maven riêng.
- Node.js đáp ứng Vite: 20.19+ hoặc 22.12+; npm.
- MariaDB 10.6+ cho nghiệp vụ, **11.7+ nếu bật MariaDB Vector**.
- MongoDB đang chạy để sử dụng đầy đủ lịch sử chatbot.
- Endpoint/model chat, Gemini API key, SMTP và Google OAuth tùy chức năng cần dùng. Không bắt buộc Docker.

## Chạy trên máy local

Các lệnh bên dưới dùng PowerShell, bắt đầu từ thư mục gốc repository.

### 1. Database

**Máy mới, database trống:** chạy lần lượt [01_soleva_schema.sql](backend/database/01_soleva_schema.sql) và [02_soleva_data.sql](backend/database/02_soleva_data.sql) trong HeidiSQL hoặc MariaDB CLI. Schema đã hợp nhất đến V13, gồm 41 bảng; bảng vector được tạo riêng khi bật RAG.

**Máy đã có dữ liệu:** backup trước, không import lại hai file trên. Schema đang ở V11 cần bổ sung [V12 — giỏ tài khoản](backend/src/main/resources/db/migration/V12__account_carts.sql) rồi [V13 — hậu mãi](backend/src/main/resources/db/migration/V13__after_sales_requests.sql). Máy cũ hơn áp dụng các migration còn thiếu theo thứ tự. Flyway mặc định tắt; chỉ bật sau khi thống nhất baseline và không sửa checksum migration đã áp dụng.

MongoDB mặc định dùng `mongodb://127.0.0.1:27017/soleva_chat`. Backend tự tạo collection/index; có thể chuẩn bị bằng [script MongoDB](backend/database/03_soleva_chat_mongodb.js).

### 2. Cấu hình backend

Chỉ sao chép mẫu khi chưa có file local:

```powershell
if (-not (Test-Path .\backend\src\main\resources\application-local.properties)) {
  Copy-Item .\backend\src\main\resources\application-local.properties.example `
    .\backend\src\main\resources\application-local.properties
}
```

Điền cấu hình database trong `application-local.properties`:

```properties
spring.datasource.url=jdbc:mariadb://localhost:3306/soleva
spring.datasource.username=YOUR_DB_USER
spring.datasource.password=YOUR_DB_PASSWORD
spring.data.mongodb.uri=mongodb://127.0.0.1:27017/soleva_chat?serverSelectionTimeoutMS=3000&connectTimeoutMS=3000&socketTimeoutMS=10000
```

File mẫu đã có các mục chat và embedding: điền URL, model và key của máy mình. **Chưa có Gemini embedding thì đổi `app.ai.rag.enabled=false` trong file local**; bật lại khi đã có key và MariaDB hỗ trợ vector. Chat cần endpoint/model hợp lệ để trả lời bằng model.

Không commit file local hoặc key thật. Chỉ chia sẻ `.example`; JAR build kèm file local có thể chứa secret nên cũng không chia sẻ.

### 3. Khởi động backend

Terminal thứ nhất:

```powershell
Set-Location .\backend
.\mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=local'
```

Trong IntelliJ: mở `backend/pom.xml`, chọn JDK 21, chạy `SolevaApplication` với **Active profiles = local**. Có thể dùng `mvn` thay Wrapper nếu đã cài Maven.

- Backend: `http://localhost:8080`.
- Health: `http://localhost:8080/actuator/health`.
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`.

### 4. Khởi động frontend

Terminal thứ hai tại gốc repository. Chỉ sao chép mẫu khi chưa có `.env.local`:

```powershell
Set-Location .\frontend
if (-not (Test-Path .env.local)) { Copy-Item .env.example .env.local }
npm ci
npm run dev -- --host 127.0.0.1 --port 5180 --strictPort
```

Mở **[http://127.0.0.1:5180](http://127.0.0.1:5180)**. Nếu chạy `npm run dev` không chỉ định cổng, dùng địa chỉ Vite in trong terminal.

Mẫu `.env.local` dùng proxy để giữ cookie Session và CSRF cùng origin:

```dotenv
VITE_API_URL=/api/v1
API_PROXY_TARGET=http://localhost:8080
```

Khi triển khai frontend/backend khác origin, cấu hình API URL, CORS và cookie theo môi trường; không viết cứng URL trong component.

### 5. Ảnh catalog và tài khoản seed

Ảnh upload không nằm trong Git. Tải bộ ảnh mẫu từ gốc repository:

```powershell
node backend/scripts/build-real-catalog.mjs --materialize
.\output\catalog-200\install-images.ps1 -ProjectRoot .
```

Nếu import bộ seed đi kèm:

| Vai trò | Email | Mật khẩu seed |
| --- | --- | --- |
| Quản trị viên | `admin@soleva.test` | `Soleva@123` |
| Khách hàng | `minh.anh@example.com` | `Soleva@123` |

Đây là tài khoản mẫu; mật khẩu có thể đã được thay đổi trên từng máy. Admin tạo tài khoản STAFF ở `/admin/nhan-vien`.

## Đường dẫn chính

| Đường dẫn | Nội dung |
| --- | --- |
| `/`, `/san-pham`, `/san-pham/:slug` | Cửa hàng và catalog |
| `/gio-hang`, `/thanh-toan` | Giỏ và checkout |
| `/tai-khoan`, `/tai-khoan/don-hang` | Hồ sơ và đơn hàng của khách |
| `/admin` | Tổng quan quản trị |
| `/admin/hau-mai` | Đơn hàng, yêu cầu hủy, đổi, trả và hoàn tiền |
| `/admin/nhan-vien`, `/admin/khuyen-mai` | Nhân viên và khuyến mãi |

Route quản trị yêu cầu đăng nhập đúng quyền. `/admin/don-hang` và `/admin/doi-hang` chuyển về tab tương ứng trong khu hậu mãi.

## Kiểm tra mã nguồn

```powershell
# Chạy trong backend/
.\mvnw.cmd verify

# Chạy trong frontend/
npm run typecheck
npm run lint
npm run build
npm run test:assistant
npm run test:staff
```

Integration test cần database riêng và cấu hình kích hoạt tương ứng. Không trỏ test có dọn fixture vào database cửa hàng. `verify` có thể bỏ qua test thiếu điều kiện; skipped không phải đã đạt. Xem [kết quả tích hợp ngày 28/11/2026](docs/INTEGRATION_CHECK_20261128.md).

## Cấu trúc repository

```text
frontend/src/
  pages/                # Trang cửa hàng và quản trị
  components/           # UI, chatbot và luồng mua hàng
  services/             # Gọi REST API
  hooks/                # Logic React dùng lại
  types/                # Kiểu TypeScript
backend/
  database/             # Hai file SQL hợp nhất và script MongoDB
  src/main/java/iuh/fit/soleva/
    core/               # Entity, DTO, model, service, repository
    infrastructure/     # Cấu hình, security, email, AI, lưu file
    presentation/       # Controller REST và xử lý lỗi
  src/main/resources/db/migration/
  src/test/
docs/
  backend/              # Hướng dẫn API và cấu hình
  reports/              # Báo cáo Word
AGENTS.md               # Quy ước làm việc
```

## Tài liệu liên quan

- [Mục lục tài liệu](docs/README.md) · [Setup thành viên](docs/TEAM_SETUP.md) · [Backend](backend/README.md).
- [RAG và user tracking](docs/AI_RAG_TRACKING.md) · [Lịch sử chat MongoDB](docs/AI_CHAT_HISTORY.md).
- [Email OTP/Google OAuth](docs/backend/SOCIAL_AND_OTP_SETUP.md) · [Thanh toán](docs/backend/PAYMENT_SETUP.md).
- [Báo cáo tích hợp và kiểm thử](docs/INTEGRATION_CHECK_20261128.md).
