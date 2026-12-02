# SOLEVA — Website giới thiệu và bán giày dép trực tuyến

**SOLEVA** là hệ thống thương mại điện tử bán giày dép gồm cửa hàng trực tuyến, khu vực quản trị vận hành và trợ lý AI tư vấn giày (`Sole`). Hệ thống xây dựng theo kiến trúc tách biệt Frontend – Backend: ứng dụng React/TypeScript giao tiếp hoàn toàn qua **REST API (`/api/v1/**`)** và **Server-Sent Events (SSE)**, không truy cập trực tiếp cơ sở dữ liệu.

---

## 1. Kiến trúc & Công nghệ

- **Phân tầng Backend (`iuh.fit.soleva`)**:
  - `presentation` (`controller`, `exception`): Tiếp nhận REST request, validate DTO đầu vào, chuẩn hóa lỗi HTTP (`400`, `401`, `403`, `404`, `409`) theo `ProblemDetail` (RFC 7807).
  - `core` (`entity`, `dto`, `model`, `repository`, `service`): Chứa toàn bộ nghiệp vụ, giao dịch `@Transactional`, kiểm tra phiên bản, tồn kho và yêu cầu đặt hàng lặp.
  - `infrastructure` (`config`, `security`, `mail`, `storage`, `mapper`): Cấu hình Spring Security, OpenAPI/Swagger, Outbox email, AI/RAG, lưu trữ ảnh cục bộ và MapStruct mapper.
- **Vai trò người dùng**: Chỉ gồm **2 vai trò** trong hệ thống là **`CUSTOMER`** (Khách hàng), **`ADMIN`** (Quản trị viên) cùng khách vãng lai (**`Guest`** qua `HttpSession`).

| Thành phần | Công nghệ & Thư viện |
| --- | --- |
| **Frontend** | React, TypeScript, Vite, React Router, Tailwind CSS, shadcn/ui, Lucide React, TanStack Query, React Hook Form, Zod, Axios/Fetch |
| **Backend** | Java 21, Spring Boot 3.5.16, Spring Security (HttpSession + CSRF), Spring Data JPA/Hibernate (`ddl-auto=validate`), JdbcTemplate, MapStruct, PDFBox, ZXing, Commons CSV |
| **Cơ sở dữ liệu** | **MariaDB** (44 bảng nghiệp vụ hợp nhất trong `01_soleva_schema.sql`, khóa tồn kho, tracking và vector) · **MongoDB** (`soleva_chat` lưu lịch sử chatbot qua Outbox) |
| **Tài liệu & Kiểm thử** | **springdoc-openapi (Swagger UI / OpenAPI 3)**, **Postman Collection**, JUnit 5, Mockito, MockMvc, MariaDB Integration Test, Node Test Runner |
| **Trợ lý AI** | Spring AI (tương thích OpenAI API), Gemini Embedding (`gemini-embedding-001`), MariaDB Vector Store, Guardrail chống Prompt Injection |

---

## 2. Chức năng chính của hệ thống

- **Cửa hàng & Danh mục**: Duyệt sản phẩm theo danh mục/giới tính/khoảng giá/màu sắc/size, chi tiết sản phẩm đa biến thể, ảnh theo màu, danh sách yêu thích (wishlist).
- **Tài khoản & Bảo mật**: Đăng ký kèm xác thực OTP email, đăng nhập/đăng xuất với cơ chế chống Session Fixation & `security_version`, đổi email/mật khẩu, quên mật khẩu và đăng nhập Google OAuth2 (khi cấu hình).
- **Giỏ hàng & Checkout**:
  - Giỏ Guest lưu trong `HttpSession`; giỏ tài khoản lưu trong bảng `account_carts`. Khi đăng nhập, hệ thống tự gộp giỏ Guest vào giỏ tài khoản một lần duy nhất (cộng dồn cùng biến thể, giữ dòng khác, không âm thầm cắt số lượng).
  - Kiểm tra lại giá khuyến mãi theo đợt, mã giảm giá (coupon), phí vận chuyển và tồn kho tại thời điểm báo giá (`quoteToken`) và tạo đơn (`Idempotency-Key`).
  - Hỗ trợ **COD** và **chuyển khoản VietQR** (tự sinh QR, thời hạn giữ đơn theo cấu hình, đối soát tự động qua BankHook Pull/Push Webhook hoặc gửi khiếu nại thanh toán).
- **Quản trị & Giả lập ĐVVC (Shipper Webhook)**:
  - Quản trị viên (`/admin`) quản lý sản phẩm, cấp mã tự tăng `SVL-*`, biến thể, danh mục, khách hàng, khuyến mãi theo đợt, email outbox, xuất CSV/PDF và thống kê doanh thu/hậu mãi.
  - Quản lý giao hàng & hậu mãi hợp nhất tại **`/admin/hau-mai`** với 5 phân khu (*Đơn hàng · Yêu cầu hủy · Đổi hàng · Trả hàng · Hoàn tiền*). Hỗ trợ cập nhật vận đơn tự động qua webhook ĐVVC (`POST /api/v1/webhooks/shipping`) lẫn xác nhận thủ công trên từng đơn/yêu cầu.
- **Hậu mãi (Hủy / Đổi tối đa 2 lần / Trả / Hoàn tiền)**:
  - **Hủy đơn**: Hủy ngay khi đơn đang `PENDING_CONFIRMATION`; gửi yêu cầu chờ Admin duyệt khi đã `CONFIRMED`.
  - **Đổi hàng**: Hỗ trợ đổi size/màu cùng sản phẩm trong hạn **14 ngày**, bắt buộc đính kèm **1–5 ảnh minh chứng**, hỗ trợ tối đa **2 lần đổi** cho mỗi sản phẩm (`soleva.after-sales.max-exchanges-per-item=2`), cho phép chọn nhiều dòng cùng lúc và tự động xác nhận nhận hàng nếu quá 14 ngày chưa xác nhận thủ công.
  - **Trả hàng & Hoàn tiền**: Bắt buộc **1–5 ảnh minh chứng** và tài khoản ngân hàng nhận hoàn, hoàn tiền theo giá thực trả sau khuyến mãi (tổng hoàn toàn bộ → `REFUNDED`, hoàn một phần → `PARTIALLY_REFUNDED`).
- **Chat hỗ trợ trực tiếp Khách ↔ Admin (Realtime SSE)**: Widget chat nổi góc phải màn hình cửa hàng và màn hình **`/admin/tin-nhan`** dùng `SupportChatController` kết hợp Server-Sent Events (`/stream`), đếm tin nhắn chưa đọc hai chiều và hỗ trợ đính kèm sản phẩm.
- **Trợ lý AI Sole**: Tư vấn chọn giày trong phạm vi cửa hàng, so sánh sản phẩm, tìm giày bằng ảnh, gợi ý phối đồ theo outfit, tra cứu đơn hàng cá nhân từ dữ liệu SQL xác thực và hướng dẫn các bước đổi, trả và hoàn tiền trong cửa hàng.

---

## 3. Yêu cầu môi trường

- **Java JDK 21** (Maven Wrapper `backend/mvnw` & `mvnw.cmd` đã đi kèm sẵn, không cần cài Maven riêng).
- **Node.js 20.19+ hoặc 22.12+** và **npm** (chạy ứng dụng React + Vite).
- **MariaDB 10.6+** cho toàn bộ dữ liệu nghiệp vụ (**MariaDB 11.7+** chỉ cần nếu bật tính năng RAG Vector `app.ai.rag.enabled=true`).
- **MongoDB** (tùy chọn khi chạy mặc định; cần chạy tại `mongodb://127.0.0.1:27017/soleva_chat` nếu muốn lưu dài hạn nhiều cuộc trò chuyện của trợ lý AI).
- **Postman** (tùy chọn để import và chạy bộ test API trong `backend/postman/`).

---

## 4. Hướng dẫn cài đặt và chạy sau khi Clone

Thực hiện các bước sau bằng **PowerShell** từ thư mục gốc repository:

### Bước 1: Tạo và nạp cơ sở dữ liệu MariaDB

Toàn bộ CSDL được gom gọn thành **duy nhất 2 file SQL chuẩn** trong `backend/database/`:
- [01_soleva_schema.sql](backend/database/01_soleva_schema.sql): Tạo database `soleva` và cấu trúc bảng, gồm các bước cập nhật cần thiết cho bản hiện tại.
- [02_soleva_data.sql](backend/database/02_soleva_data.sql): Nạp dữ liệu khởi tạo, tài khoản mẫu và 200 mẫu giày Biti's demo.

Chạy lần lượt **file schema** rồi **file dữ liệu mẫu**:

```powershell
# Tạo database `soleva` và toàn bộ 44 bảng (chạy 1 lần trên DB mới)
cmd.exe /d /c "mariadb --default-character-set=utf8mb4 -u root -p < backend\database\01_soleva_schema.sql"

# Nạp dữ liệu cửa hàng mẫu, 200 mẫu giày Biti's và tài khoản demo
cmd.exe /d /c "mariadb --default-character-set=utf8mb4 -u root -p < backend\database\02_soleva_data.sql"
```

Cũng có thể mở hai file trong HeidiSQL hoặc DBeaver và chạy lần lượt. Với database đã có dữ liệu, sao lưu và đối chiếu schema hiện tại với hai file SQL trước khi cập nhật. Hai file dùng để khởi tạo database mới.

- **MongoDB (tùy chọn cho lịch sử AI)**: mặc định kết nối `mongodb://127.0.0.1:27017/soleva_chat`. Dùng `MONGODB_URI` để đổi kết nối hoặc `AI_HISTORY_ENABLED=false` nếu chạy không lưu lịch sử chatbot. Có thể khởi tạo index bằng [03_soleva_chat_mongodb.js](backend/database/03_soleva_chat_mongodb.js).
- **Ảnh catalog 200 mẫu (tùy chọn)**: ảnh upload không commit trong Git; để tải bộ ảnh thật về `backend/uploads/catalog/`:

```powershell
node backend/scripts/build-real-catalog.mjs --materialize
.\output\catalog-200\install-images.ps1 -ProjectRoot .
```

### Bước 2: Cấu hình kết nối Backend

[application.properties](backend/src/main/resources/application.properties) mặc định trỏ tới MariaDB local tại `jdbc:mariadb://localhost:3306/soleva`. Tạo file cấu hình local và điền thông tin kết nối đúng với máy. Cũng dùng file này để bật SMTP, Google OAuth, AI hoặc VietQR khi cần. Giữ file cấu hình riêng ngoài Git.

```powershell
if (-not (Test-Path .\backend\src\main\resources\application-local.properties)) {
  Copy-Item .\backend\src\main\resources\application-local.properties.example `
    .\backend\src\main\resources\application-local.properties
}
```

### Bước 3: Khởi động Backend (Spring Boot)

Mở Terminal 1 tại thư mục gốc:

```powershell
Set-Location .\backend
# Chạy với cấu hình mặc định:
.\mvnw.cmd spring-boot:run

# Nếu đã tạo và điền cấu hình local, dùng lệnh này thay cho lệnh trên:
.\mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=local'
```

*(Hoặc mở `backend/pom.xml` trong IntelliJ IDEA, chọn Project SDK **JDK 21** và Run class `iuh.fit.soleva.SolevaApplication`).*

- Backend API gốc: http://localhost:8080
- Health Check: http://localhost:8080/actuator/health (trả về `200 {"status":"UP"}`)

### Bước 4: Khởi động Frontend (React + Vite)

Mở Terminal 2 tại thư mục gốc:

```powershell
Set-Location .\frontend
if (-not (Test-Path .env.local)) { Copy-Item .env.example .env.local }
npm ci
npm run dev
```

Mở trình duyệt tại địa chỉ Vite hiển thị trong terminal (thường là http://localhost:5173). File `.env.local` cấu hình proxy `/api/v1` → `http://localhost:8080` để giữ cùng origin cho Session Cookie (`JSESSIONID`) và `X-CSRF-TOKEN`.

### Bước 5: Tài khoản mẫu đăng nhập ngay

| Vai trò | Email | Mật khẩu |
| --- | --- | --- |
| **Quản trị viên (`ADMIN`)** | `admin@soleva.test` | `Soleva@123` |
| **Khách hàng (`CUSTOMER`)** | `minh.anh@example.com` | `Soleva@123` |

---

## 5. Tài liệu API (Swagger / OpenAPI) & Postman Collection

### Swagger / OpenAPI 3

- **Swagger UI**: http://localhost:8080/swagger-ui/index.html
- **OpenAPI JSON**: http://localhost:8080/v3/api-docs

Vì bảo mật hệ thống (`SecurityConfig`), các đường dẫn `/swagger-ui/**`, `/v3/api-docs/**` và `/actuator/**` (trừ `/actuator/health`) yêu cầu đăng nhập quyền **`ROLE_ADMIN`**:
1. Đăng nhập tài khoản Admin (`admin@soleva.test` / `Soleva@123`) qua giao diện web hoặc `POST /api/v1/auth/login` trong cùng trình duyệt.
2. Mở lại http://localhost:8080/swagger-ui/index.html để xem các API được công bố. Với yêu cầu ghi dữ liệu cần CSRF, lấy token từ `GET /api/v1/auth/csrf` trong cùng phiên.

### Postman Collection (`backend/postman/`)

| File Collection | Nội dung & Mục đích |
| --- | --- |
| [SOLEVA Full API](backend/postman/SOLEVA_Full_API.postman_collection.json) | Bộ kiểm thử 79 yêu cầu cho giỏ hàng, đơn hàng, vận chuyển giả lập, hậu mãi và API quản trị. Dùng database thử nghiệm và chọn ảnh mẫu cho bước tải minh chứng. |
| [`N03-N04.postman_collection.json`](backend/postman/N03-N04.postman_collection.json) | Bộ kiểm thử chi tiết module Danh mục, Sản phẩm & Biến thể (màu/size, lọc tồn kho, kiểm tra ảnh). |
| [`N05-N08.postman_collection.json`](backend/postman/N05-N08.postman_collection.json) | Bộ kiểm thử mở rộng Catalog upload ảnh, publish và checkout cơ bản. |

**Cách chạy trên Postman**

1. Import collection muốn kiểm tra và đọc hướng dẫn trong từng collection.
2. Chạy backend với database thử nghiệm đã nạp schema và dữ liệu mẫu. Chỉnh URL của collection nếu backend dùng cổng khác.
3. Chạy các yêu cầu theo thứ tự. Với thao tác yêu cầu đăng nhập, dùng cùng phiên để lấy token CSRF và gửi yêu cầu.

---

## 6. Kiểm thử tự động (Unit Test, Integration Test & Frontend)

### Backend (`backend/`)

```powershell
Set-Location .\backend

# Chạy toàn bộ unit test, controller MockMvc & security tests (không cần DB ngoài):
.\mvnw.cmd clean test

# Đóng gói & verify JAR:
.\mvnw.cmd clean verify
```

Các test tích hợp có điều kiện riêng về MariaDB, MongoDB và tên database thử nghiệm. Kiểm tra điều kiện của lớp test trước khi chạy. Maven báo `Skipped` cho ca đã bỏ qua. [Báo cáo kiểm thử](docs/INTEGRATION_CHECK_20261128.md)

### Frontend (`frontend/`)

```powershell
Set-Location .\frontend
npm run typecheck
npm run lint
npm run build
npm run test:exchanges
npm run test:refunds
npm run test:promotions
npm run test:product-defaults
npm run test:assistant
```

---

## 7. Cấu trúc thư mục Repository

```text
├── README.md                              # Hướng dẫn cài đặt, chạy và kiểm thử toàn dự án
├── AGENTS.md                              # Quy ước phát triển chung
├── frontend/                              # Ứng dụng React + TypeScript + Vite
│   ├── src/
│   │   ├── pages/                         # Trang cửa hàng (/) & quản trị (/admin/**)
│   │   ├── components/                    # UI component, giỏ hàng, chat hỗ trợ & AI
│   │   ├── services/                      # Lớp gọi REST API tập trung
│   │   ├── hooks/                         # Custom React hooks
│   │   └── types/                         # Định nghĩa kiểu TypeScript
│   └── tests/                             # Bộ kiểm thử unit frontend
├── backend/                               # Ứng dụng Java 21 / Spring Boot 3.5.16
│   ├── database/
│   │   ├── 01_soleva_schema.sql           # Cấu trúc MariaDB
│   │   ├── 02_soleva_data.sql             # Dữ liệu seed cửa hàng + 200 sản phẩm Biti's
│   │   └── 03_soleva_chat_mongodb.js      # Script index MongoDB lịch sử AI
│   ├── postman/                           # Bộ Postman Collection kiểm thử REST API
│   ├── scripts/                           # Script tải ảnh catalog demo
│   └── src/
│       ├── main/java/iuh/fit/soleva/
│       │   ├── presentation/              # REST controller và xử lý lỗi HTTP
│       │   ├── core/                      # Entity, DTO, repository và service
│       │   └── infrastructure/            # Security, OpenAPI, email, lưu file và AI
│       ├── main/resources/
│       │   ├── application.properties
│       │   └── application-local.properties.example
│       └── test/java/iuh/fit/soleva/      # Kiểm thử unit, MockMvc và tích hợp
└── docs/                                  # Tài liệu thiết kế, sơ đồ UML/ERD & báo cáo đồ án
```

- [Báo cáo đồ án V2](docs/reports/BaoCao_LapTrinhWWW_Nhom6_BanGiayDep_V2.docx)
- [Nhật ký sử dụng AI nhóm 6](docs/reports/NhatKySuDungAI_Nhom6_SOLEVA.docx)
