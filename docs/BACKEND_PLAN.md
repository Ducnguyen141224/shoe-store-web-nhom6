# Kế hoạch backend SOLEVA

**Cập nhật 27/11/2026:** Chức năng nhận bản tin (Newsletter) đã được gỡ khỏi giao diện, API và luồng gửi mail. Các đề mục Newsletter bên dưới là kế hoạch cũ, không còn nằm trong phạm vi hiện tại. Form Liên hệ và email tài khoản/đơn hàng vẫn hoạt động.

Ngày khảo sát: 14/10/2026. Cập nhật cấu trúc: 15/10/2026. Trạng thái: khung Java Maven và package theo tầng `core`, `infrastructure`, `presentation`; chưa hiện thực backend.

Cập nhật database 20/10/2026: `backend/pom.xml` dùng Spring Boot 3.5.16, Java 21; đã thêm thư viện API, bảo mật, OAuth2, JPA/MariaDB, Flyway, email, Actuator, OpenAPI, mapping, CSV/PDF/QR và kiểm thử. Cấu hình kết nối mẫu dùng biến môi trường trong `backend/src/main/resources/application.properties`; chưa thêm class Java hoặc migration. Danh mục và cách kiểm tra hiện tại nằm trong `backend/README.md`.

Mục tiêu đã được người dùng xác nhận: hoàn chỉnh các chức năng trên giao diện hiện tại, kể cả phần mở rộng, đồng thời đáp ứng yêu cầu bài tập lớn. Các quyết định có chữ “đề xuất” bên dưới là phương án thiết kế, chưa phải nghiệp vụ đã được người dùng phê duyệt. Chưa tạo Java, SQL migration hay sửa mã frontend trong đợt cập nhật database này.

## 1. Căn cứ và hiện trạng

Đã đối chiếu AGENTS.md, README.md, PRODUCT.md, cấu trúc src, định tuyến, các kiểu TypeScript, dữ liệu minh họa, các luồng mua hàng và quản trị; đọc nội dung tài liệu đăng ký đề tài và hai bản báo cáo Word; đọc mô hình miền và các sơ đồ hoạt động/tuần tự về danh mục, biến thể và đặt hàng.

Nguồn nghiệp vụ trong workspace:

- `23648601_DangkyDetai_React_Vite.docx`.
- `BaoCao_LapTrinhWWW_Nhom6_BanGiayDep.docx`.
- `BaoCao_LapTrinhWWW_Nhom6_BanGiayDep_v1.docx`, có bảng F01–F16, NFR01–NFR09 và BR01–BR10.
- `docs/uml/soleva-domain-model.puml`.
- `docs/diagrams/usecases-uml/*.puml`.

Tại thời điểm khảo sát ban đầu chưa thấy ứng dụng Spring Boot, pom.xml, Gradle, entity Java, SQL schema hay API contract trong workspace. Theo yêu cầu tiếp theo, đã tạo `backend/pom.xml`, khai báo dependencies Spring Boot/MariaDB và tạo các package trống; chưa có mã Java. Backend ở repository khác, nếu có, cần được đối chiếu trước khi hiện thực.

Frontend dùng React/Vite/TypeScript và đã được chuyển vào `frontend/` theo yêu cầu ngày 14/10/2026. `backend/` có khung Java Maven, Java 21 và package gốc `iuh.fit.soleva`; các package được giữ trong Git bằng `.gitkeep`, chưa hiện thực ứng dụng Spring Boot. `QueryClientProvider` đã có; chưa có service layer gọi API, useQuery/useMutation cho nghiệp vụ. Tài liệu và sơ đồ thể hiện thiết kế dự kiến, không chứng minh chức năng backend đã chạy.

Kiểm tra nền ngày 14/10/2026: `npm run typecheck` và `npm run lint` hoàn thành không báo lỗi. Đây là kiểm tra tĩnh frontend, không phải kiểm chứng backend hay chạy thử các chức năng trên trình duyệt. Chưa xác minh kết nối tới MariaDB local hoặc MariaDB Cloud; cần chuẩn bị database development và database test riêng trước khi hiện thực.

| Khu vực | Hiện trạng đọc được | Việc cần thực hiện |
|---|---|---|
| Sản phẩm | 12 mẫu trong frontend/src/data/products.ts, lọc/sắp xếp tại trình duyệt | Catalog trong MariaDB, phân trang và bộ lọc tại API |
| Biến thể | Product chứa colors, sizes, unavailableSizes, stock tổng; admin có bộ sinh ma trận màu–size | variantId/SKU và tồn kho riêng từng tổ hợp; dữ liệu builder phải được gửi lên server |
| Xác thực | Route thực dùng AuthPage → NeumorphicAuth; submit chỉ chờ rồi chuyển trang | Đăng ký/đăng nhập/đăng xuất thật; bổ sung trường đăng ký theo đề tài |
| Phân quyền | App.tsx chưa có bảo vệ route admin/tài khoản/checkout | Bảo vệ API bằng Spring Security, route guard hỗ trợ trải nghiệm |
| Giỏ hàng | React Context trong bộ nhớ; mất khi tải lại trang | HttpSession phía backend theo yêu cầu bài tập |
| Giảm giá | Ba mã minh họa được kiểm tra trong CartPage; discount không đi qua checkout | Một dịch vụ tính tiền dùng chung cho giỏ, checkout và đơn hàng |
| Checkout | Tự tính phí, xóa giỏ, truyền DemoReceipt qua router state | Tạo đơn giao dịch thật; chỉ xóa giỏ sau commit; trang thành công tải lại từ API |
| Thanh toán | Có lựa chọn COD/QR; receipt không giữ lựa chọn; trang thành công hiển thị COD | Lưu paymentMethod và paymentStatus riêng, có luồng QR thực |
| Đơn hàng khách | Dùng orders chung, dựng chi tiết giả từ số món | Truy vấn đúng chủ sở hữu, dữ liệu OrderItem thật, hủy/mua lại/đánh giá |
| Sản phẩm admin | Form và upload chưa lưu; builder giữ state nội bộ | CRUD, ảnh, biến thể, draft/publish, kiểm tra tham chiếu |
| Danh mục admin | Mảng cứng, nút thêm/sửa/xóa chưa nối nghiệp vụ | CRUD, tra cứu, ẩn/hiện, kiểm tra xóa |
| Khách hàng admin | Thêm/khóa/xóa trong state; xuất file và reset mật khẩu chỉ báo toast | Tài khoản thật, thư mời đặt mật khẩu, khóa phiên, xuất dữ liệu, khôi phục mật khẩu |
| Đơn admin | Chỉ thay trạng thái trong state, chưa sửa số lượng từng dòng | API cập nhật số lượng bắt buộc theo đề tài; trạng thái hợp lệ; PDF |
| Dashboard | Chỉ số, tăng trưởng, biểu đồ và top sản phẩm minh họa | Truy vấn tổng hợp có định nghĩa doanh thu và khoảng thời gian rõ ràng |
| Wishlist | State riêng ở từng component, header trỏ về tài khoản | Danh sách lưu bền cho khách đăng nhập, đồng bộ các nút tim |
| Tài khoản | Thông tin cứng; đổi mật khẩu và đăng xuất chưa hoạt động | Profile, đổi/quên mật khẩu, xác thực lại khi cần |
| Nội dung phụ trợ | Newsletter chưa submit; nhiều liên kết footer là #; social login chưa có hành động | Newsletter, trang nội dung, liên hệ, cấu hình social URL và OAuth |

Các thành phần có thể tái sử dụng: AdminShell, DataTable, ProductCard, ProductMedia, ProductDetail, ProductListing, CheckoutForm, ProductVariantBuilder, AccountNav và CartProvider sau khi thay nguồn dữ liệu. AuthForm/LoginPage/RegisterPage cũ cần kiểm tra tham chiếu khi tích hợp, không nối API nhầm vào form không được route sử dụng. ReviewsSection tồn tại nhưng không được HomePage hiện tại render; nghiệp vụ đánh giá vẫn nằm trong phạm vi do nút đánh giá ở lịch sử đơn.

## 2. Phạm vi và thứ tự ưu tiên

### 2.1. Yêu cầu môn học phải đạt trước

- F01–F03: xem, tìm kiếm/lọc và chi tiết sản phẩm từ database.
- F04: giỏ hàng bằng Session, dùng cho Guest và Customer, không tạo bảng carts/cart_items.
- F05–F06: đăng ký, email đăng ký thành công, đăng nhập và đăng xuất.
- F07–F08: chỉ đặt hàng khi đã đăng nhập và giỏ không rỗng; lưu đơn + chi tiết nhất quán, email xác nhận và xóa giỏ sau thành công.
- F10–F14: tra cứu và CRUD quản trị, bảo vệ Admin, ràng buộc xóa, sửa số lượng mặt hàng trong đơn và tính lại tổng.
- F15: lựa chọn màu–size hợp lệ.
- Validation nghiệp vụ nằm ở tầng ứng dụng. Không dùng Function, Check Constraint hay Stored Procedure thay cho kiểm tra theo đề bài; khóa chính, khóa ngoại, NOT NULL và UNIQUE bảo vệ toàn vẹn dữ liệu song song với service validation.

### 2.2. Phần mở rộng đã nằm trong phạm vi hoàn chỉnh

- F09, F16: lịch sử/chi tiết đơn, cập nhật trạng thái; hủy và mua lại.
- Tồn kho theo SKU, xử lý tranh chấp khi nhiều người mua cùng biến thể.
- Wishlist, đánh giá từ đơn đã hoàn thành.
- Voucher, phí vận chuyển, COD và chuyển khoản QR.
- Quên/đổi mật khẩu, khóa/mở tài khoản, tạo khách hàng từ admin.
- Upload nhiều ảnh, ảnh đại diện, bản nháp/ngừng bán.
- Dashboard, tìm kiếm toàn khu admin, xuất danh sách, PDF đơn hàng.
- Newsletter, trang hỗ trợ/chính sách/hướng dẫn, liên hệ; liên kết mạng xã hội.
- OAuth theo các nhà cung cấp đang có nút trên form: Facebook, LinkedIn, X; phải đánh giá khả năng cấp ứng dụng và cấu hình callback trước khi coi từng nhà cung cấp là sẵn sàng.

Tách giai đoạn là để kiểm chứng từng luồng; không coi các chức năng mở rộng là đã hoàn thành chỉ vì giao diện có nút. Các hành vi thuần trình bày như dark mode, animation, menu, carousel không cần API riêng. Các câu quảng cáo về đổi trả/bảo hành không tự động tạo thành một hệ thống xử lý trả hàng; cần thống nhất nội dung chính sách và cung cấp kênh liên hệ thực.

## 3. Kiến trúc đề xuất

Một ứng dụng Spring Boot tổ chức theo tầng, một MariaDB và frontend React độc lập. Repository gồm `frontend/` và `backend/`; khung Java Maven trong `backend/` đã có dependencies Spring Boot, sẽ bổ sung class khởi động và nghiệp vụ ở giai đoạn triển khai. Package gốc `iuh.fit.soleva` có ba nhóm `core`, `infrastructure`, `presentation`, theo hướng gần mẫu học trên lớp đã được người dùng chọn. Những chức năng như tài khoản, catalog, giỏ, đơn, thanh toán là nhóm nghiệp vụ để phân công, không phải package cấp gốc riêng.

`core` chứa entity/DTO/model và các tầng service/repository. `infrastructure` chứa config/security/mail/storage/mapper. `presentation` chứa REST controller và xử lý lỗi HTTP. Controller gọi service; service xử lý quy tắc và transaction, gọi repository và các dịch vụ kỹ thuật cần thiết. `core.repository` dùng Spring Data JPA, không có tầng persistence thứ hai lặp CRUD. Giỏ Session nằm trong `core.model`, không tạo bảng hoặc repository cho giỏ.

React đảm nhiệm giao diện client; Spring MVC REST API trả JSON, không render trang React qua ViewResolver. Báo cáo mô tả chính xác “React kết hợp Spring MVC REST API, backend tổ chức theo tầng”. Khung hiện tại mới có package trống, chưa có implementation để kiểm chứng MVC. Tham khảo cây package và trách nhiệm cụ thể trong `backend/README.md`.

Luồng xử lý: React → service API → Spring Security → Controller → Service có transaction → Repository/JPA → MariaDB. Controller nhận/trả DTO; không trả entity JPA trực tiếp. Quyền sở hữu dữ liệu được kiểm tra ở service. Gửi mail, lưu ảnh và thanh toán đi qua các adapter riêng.

```mermaid
flowchart LR
    UI[React và TanStack Query] --> API[Spring Security và REST API]
    API --> SVC[Service nghiệp vụ]
    SVC --> SESSION[Giỏ hàng HttpSession]
    SVC --> DB[(MariaDB)]
    DB --> MAIL[Worker email outbox]
    MAIL --> SMTP[SMTP]
    SVC --> FILES[Lưu ảnh]
    SVC --> PAY[COD và QR]
```

| Nhóm chức năng để phân công | Trách nhiệm |
|---|---|
| auth | Xác thực Session, CSRF, mật khẩu, khôi phục, OAuth |
| user | Hồ sơ, khách hàng admin, role, trạng thái, nhóm khách |
| catalog | Danh mục, sản phẩm, màu, size, ảnh, biến thể, tìm kiếm |
| inventory | Tồn theo variant, điều chỉnh và lịch sử tồn |
| cart | Giỏ Session, phiên bản giỏ, voucher được chọn |
| pricing | Đơn giá hiện hành, giảm giá, vận chuyển, báo giá |
| order | Tạo đơn, snapshot, lịch sử, sửa số lượng, hủy/mua lại |
| payment | COD, hướng dẫn QR, xác nhận/đối soát và hoàn tiền |
| promotion | Voucher và hạn mức sử dụng |
| wishlist | Danh sách sản phẩm yêu thích |
| review | Đánh giá và kiểm tra giao dịch mua hàng |
| engagement | Newsletter, liên hệ |
| reporting | Dashboard, xuất danh sách, PDF |
| content | Chính sách/hỗ trợ, bảng size, cấu hình công khai |
| notification | Email template, hàng đợi trong DB, retry |
| Nền tảng dùng chung | DTO/phân trang, lỗi HTTP, thời gian, cấu hình, logging; đặt tại các package tầng tương ứng |

Không cần microservices, Kafka, Elasticsearch hay Redis cho quy mô bài tập. Session trong bộ nhớ của một instance phù hợp yêu cầu; restart backend hoặc hết hạn phiên sẽ mất giỏ tạm thời. Không hứa đồng bộ giỏ giữa nhiều thiết bị. Nếu sau này chạy nhiều instance mới đánh giá lưu Session phân tán và đối chiếu lại yêu cầu môn học.

### Nền tảng kỹ thuật

- Đề xuất Java 21 và Maven Wrapper. Máy khảo sát có Java 21.0.4; cần xác nhận javac/JAVA_HOME và cập nhật bản vá JDK khi triển khai. Chưa tìm thấy mvn hoặc docker trong PATH ở lần kiểm tra này; Maven Wrapper giúp không phụ thuộc Maven cài toàn máy.
- Đã chốt Spring Boot 3.5.16 tương thích Java 21; parent quản lý các thư viện nền tảng, springdoc 2.8.17 theo bảng tương thích Boot 3.5. Không dùng dependency snapshot hay latest động. Plugin repackage tạm bỏ qua đến khi có main class.
- Spring Web MVC, Security, Data JPA, Validation, Mail và MariaDB Connector/J; test bằng Spring Boot Test/Security Test và MariaDB riêng.
- Đã thêm `flyway-core` và `flyway-mysql` theo BOM để hỗ trợ migration MariaDB; chưa có migration. JPA dùng `ddl-auto=validate`, không tự cập nhật schema. Flyway mặc định tắt đến khi baseline database có sẵn.
- OpenAPI là hợp đồng API; đã thêm springdoc WebMVC UI để sinh Swagger sau khi có controller. Testcontainers MariaDB nằm ở test scope, chỉ dùng khi có Docker; không thêm H2 thay thế MariaDB.
- Chưa kết nối hoặc xác nhận host, port, credential, TLS và quyền của tài khoản MariaDB. Cấu hình mẫu nhận toàn bộ thông tin nhạy cảm qua biến môi trường.

Tài liệu chính thức đã đối chiếu: [Spring Boot system requirements](https://docs.spring.io/spring-boot/system-requirements.html), [MariaDB Connector/J](https://mariadb.com/docs/connectors/mariadb-connector-j/about-mariadb-connector-j), [Flyway MariaDB](https://documentation.red-gate.com/flyway/reference/database-driver-reference/mariadb), [Testcontainers MariaDB](https://java.testcontainers.org/modules/databases/mariadb/). Các phiên bản do Spring Boot BOM quản lý được giữ đồng bộ với Spring Boot 3.5.16.

## 4. Xác thực và Session

Chọn Session cookie cho xác thực và giỏ hàng, phù hợp yêu cầu đã đăng ký. Guest là trạng thái chưa đăng nhập, không có bản ghi tài khoản Guest. Role lưu CUSTOMER hoặc ADMIN; ADMIN được dùng chức năng Customer theo tài liệu.

1. Frontend lấy CSRF token qua GET `/api/v1/auth/csrf`; server tạo Session khi cần.
2. Frontend gửi cookie qua credentials và token trong header cho các request thay đổi dữ liệu, kể cả giỏ Guest, login, register, logout.
3. Đăng nhập qua cơ chế của Spring Security, lưu SecurityContext đúng cách; đổi session ID để chống session fixation nhưng giữ giỏ Guest trong phiên.
4. Sau login/logout lấy CSRF token mới; GET `/auth/me` khôi phục trạng thái khi reload.
5. Logout hủy phiên và cache dữ liệu cá nhân; đề xuất giỏ cũng được xóa cùng phiên. Session timeout cấu hình được, dự kiến 30 phút không hoạt động; UI phải thông báo khi phiên hết hạn.
6. Khi khóa tài khoản hoặc đổi/reset mật khẩu: tăng securityVersion trong DB; kiểm tra version/trạng thái ở request được xác thực để thu hồi phiên cũ. Trạng thái trong Session không phải nguồn duy nhất cho quyết định khóa tài khoản.

Cookie Session dùng HttpOnly, SameSite phù hợp và Secure ở môi trường HTTPS. Dev ưu tiên Vite proxy cùng origin, base URL lấy từ VITE_API_URL; nếu chạy hai origin thì CORS chỉ cho phép origin cấu hình và allow credentials, không wildcard. Giữ CSRF khi dùng cookie; [Spring Security có hướng dẫn riêng cho SPA và vòng đời token](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html).

Thông tin đăng ký gồm họ tên, email, số điện thoại, mật khẩu và xác nhận mật khẩu. Không yêu cầu địa chỉ khi đăng ký. Khách hàng có thể bổ sung địa chỉ trong hồ sơ tài khoản; địa chỉ giao hàng bắt buộc phải được cung cấp hoặc xác nhận khi đặt hàng.

Mật khẩu dùng PasswordEncoder, không log/serialize password hash. Đăng ký chỉ tạo CUSTOMER, không nhận role từ client. Quên mật khẩu trả thông báo chung, rate limit, token ngẫu nhiên lưu dạng hash, có hạn và dùng một lần. Admin tạo khách hàng bằng thư mời đặt mật khẩu, không email mật khẩu dạng rõ. OAuth dùng identity provider + subject duy nhất; không tự liên kết tài khoản chỉ vì provider trả cùng một email chưa được xác minh.

## 5. Mô hình dữ liệu dự kiến

### 5.1. Quy ước chung

- Khóa nội bộ BIGINT IDENTITY; JSON ID dùng chuỗi nhất quán để tránh giới hạn số nguyên JavaScript. Slug và orderCode là định danh hiển thị riêng.
- Tiền dùng BigDecimal/DECIMAL(19,0), đơn vị VND; API trả chuỗi số thập phân và currency. Mapper frontend chuyển sang dữ liệu hiển thị có kiểm tra giới hạn; mọi phép tính nghiệp vụ ở backend.
- Chuỗi tiếng Việt dùng NVARCHAR, email có trường normalizedEmail phục vụ unique case-insensitive.
- Lưu thời gian UTC bằng kiểu SQL phù hợp và Instant; API ISO 8601 có timezone; hiển thị và chốt ngày báo cáo theo Asia/Ho_Chi_Minh.
- Những entity có chỉnh sửa đồng thời dùng version số nguyên cho optimistic locking. Các giao dịch tồn kho dùng khóa phù hợp trong transaction.
- Enum lưu chuỗi mã ổn định; nhãn tiếng Việt nằm ở frontend. Không dùng “Đang giao hàng” làm mã trạng thái database.

### 5.2. Bảng cốt lõi

| Bảng | Các trường quan trọng | Ràng buộc |
|---|---|---|
| roles | id, code, name | code duy nhất |
| users | id, roleId, fullName, email, normalizedEmail, phone, passwordHash, address, dateOfBirth, status, customerGroup, securityVersion, timestamps, version | normalizedEmail duy nhất; passwordHash không trả API |
| categories | id, code, slug, name, description, active, displayOrder, version | code/slug duy nhất |
| products | id, categoryId, code, slug, name, description, material, gender, price, compareAtPrice, lifecycleStatus, publishedAt, version | code/slug duy nhất; giá hợp lệ ở service |
| colors | id, code, name, hexValue, active | code duy nhất; không lấy tên màu làm FK |
| sizes | id, code, label, system, sortOrder, active | code duy nhất; hỗ trợ size EU và khả năng thêm nửa size |
| product_variants | id, productId, colorId, sizeId, sku, stockQuantity, active, version | SKU duy nhất; unique(productId, colorId, sizeId) |
| product_images | id, productId, colorId tùy chọn, storageKey, altText, position, isPrimary | Chỉ một ảnh chính cho sản phẩm; file do server quản lý |
| orders | id, orderCode, userId, recipient/email/phone/address snapshot, note, status, paymentMethod, subtotal, discountAmount, shippingFee, totalAmount, orderedAt, version | orderCode duy nhất; người đặt lấy từ principal |
| order_items | id, orderId, variantId, SKU/name/color/size/image snapshot, quantity, unitPrice, lineTotal | FK giữ variant; snapshot giữ lịch sử |
| order_status_history | id, orderId, fromStatus, toStatus, actorId, reason, occurredAt | Ghi trong transaction chuyển trạng thái |
| inventory_movements | id, variantId, orderId tùy chọn, delta, reason, actorId, occurredAt, operationKey | operationKey chống ghi hai lần |
| email_outbox | id, eventKey, template, recipient, payload, status, attempts, nextAttemptAt, lastError | eventKey duy nhất theo sự kiện |
| order_requests | id, userId, idempotencyKey, fingerprint, orderId, createdAt | unique(userId, idempotencyKey) |

### 5.3. Bảng cho chức năng mở rộng

| Bảng | Mục đích và quy tắc |
|---|---|
| coupons | Mã chuẩn hóa, kiểu phần trăm/số tiền, giá trị, trần giảm, giá trị đơn tối thiểu, thời hạn, tổng lượt, giới hạn mỗi khách, active, version |
| coupon_redemptions | Liên kết coupon/user/order, trạng thái sử dụng; unique coupon–order; cập nhật hạn mức trong transaction |
| payments | orderId, method, amount, currency, status, reference, confirmedBy/At; giữ trạng thái thanh toán độc lập trạng thái giao hàng |
| payment_events | Event/reference từ nhà cung cấp, trạng thái xử lý; unique để chống webhook/đối soát lặp |
| refunds | paymentId, amount, status, reason, reference; theo dõi hoàn tiền thực thay vì chỉ đổi nhãn đơn |
| wishlist_items | unique(userId, productId), createdAt |
| reviews | userId, productId, orderItemId, rating, title, content, status, timestamps; unique orderItemId cho một đánh giá mỗi dòng mua |
| password_action_tokens | userId, tokenHash, purpose, expiresAt, usedAt; dùng cho reset và lời mời đặt mật khẩu |
| external_identities | userId, provider, subject; unique(provider, subject) |
| newsletter_subscriptions | normalizedEmail unique, status, consentAt/source, tokenHash xác nhận/hủy |
| contact_messages | Thông tin liên hệ, chủ đề, nội dung, trạng thái xử lý |
| content_pages | slug unique, title, body, published, updatedAt; nội dung phải được chủ dự án cung cấp/xác nhận |
| audit_logs | actor, action, entity, entityId, thay đổi cần thiết, thời gian; không lưu bí mật |

Shipping policy và ngưỡng nhóm khách có thể là cấu hình ứng dụng ở bản đầu, chưa cần xây bảng settings tổng quát. Đề xuất customerGroup = NEW/REGULAR/VIP tách biệt accountStatus = INVITED/ACTIVE/LOCKED; nhóm khách do admin chọn để phù hợp form hiện có. Thống kê chi tiêu/lượt mua luôn tính từ đơn thật.

Quan hệ chính: Role → Users → Orders → OrderItems → ProductVariants → Products → Categories. Mỗi variant tham chiếu Color và Size. Cart/CartItem là đối tượng Session, chỉ giữ variantId + quantity và trạng thái voucher/version, không giữ entity JPA hoặc coi giá cache là giá có thẩm quyền.

### 5.4. Xóa và thay đổi dữ liệu

- Danh mục có bất kỳ sản phẩm nào: từ chối xóa, kể cả sản phẩm đang ẩn.
- Sản phẩm/biến thể từng có OrderItem: từ chối xóa vật lý, cho ngừng bán/ẩn.
- Khách hàng từng có đơn, kể cả đơn hủy: từ chối xóa; có thể khóa.
- FK không cascade xóa từ user/product/variant sang đơn và chi tiết đơn.
- Color/Size đang được variant dùng: từ chối xóa; rename không đổi ID và không đổi snapshot đơn cũ.
- Khi sản phẩm/biến thể chưa có đơn được xóa: giỏ Session còn tham chiếu phải hiển thị “không còn khả dụng”, không lỗi 500; wishlist liên quan được dọn có kiểm soát.
- Không thay màu/size định danh của variant đã bán; muốn tổ hợp mới thì tạo variant mới. Tên hiển thị có thể đổi nhưng lịch sử đơn giữ snapshot.
- Service kiểm tra trước, FK/unique vẫn xử lý race condition và được ánh xạ thành lỗi 409 rõ ràng.

## 6. Quy tắc giá, tồn kho, đơn hàng và thanh toán

### 6.1. Một nguồn tính tiền

Đề xuất giai đoạn đầu giá nằm ở Product, các màu/size dùng chung giá như UI hiện tại. Tồn kho nằm ở ProductVariant. Tách lifecycleStatus DRAFT/ACTIVE/INACTIVE khỏi badge NEW/BESTSELLER/SALE. Hết hàng là kết quả tồn kho, không đồng nghĩa ngừng bán.

- NEW: dựa ngày publish và khoảng ngày cấu hình.
- BESTSELLER/phổ biến: theo số lượng của đơn hoàn thành trong khoảng báo cáo; không dùng cờ dữ liệu giả. Sản phẩm có cùng điểm được sắp tiếp theo ID để phân trang ổn định.
- SALE: compareAtPrice lớn hơn price; compareAtPrice không phải giá vốn.
- Bộ lọc size + màu + còn hàng phải khớp cùng một variant.
- Server trả subtotal, discountAmount, shippingFee, totalAmount, currency; giỏ và checkout dùng chung kết quả.
- Đề xuất giữ mức hiện tại làm cấu hình ban đầu: phí 30.000đ, miễn phí từ subtotal 1.500.000đ trước giảm giá. Đây là chính sách đề xuất dựa trên frontend, không phải yêu cầu cố định của môn học.
- Voucher chỉ áp dụng trên tiền hàng, một mã mỗi đơn; giảm không vượt subtotal, quy tắc làm tròn VND thống nhất. Kiểm tra lại thời hạn/hạn mức khi tạo đơn, không chỉ khi bấm Áp dụng.
- API checkout trả quoteToken/fingerprint gắn với phiên bản giỏ, giá, voucher và chính sách phí. Nếu dữ liệu thay đổi khi xác nhận, trả 409 QUOTE_CHANGED và báo giá mới để khách xem lại, không âm thầm đặt với tổng khác.
- Lưu snapshot quy tắc voucher/ship và số tiền vào đơn để việc thay cấu hình không làm đổi đơn cũ.

### 6.2. Chính sách tồn kho đề xuất

Trừ tồn khả dụng ngay khi transaction tạo đơn commit, kể cả đơn đang chờ xác nhận. Giỏ hàng không giữ tồn. Khi hủy hợp lệ hoặc QR hết hạn, hoàn tồn đúng một lần. Cách này tránh cho hai khách cùng mua đôi cuối; tài liệu nguồn chưa chốt thời điểm trừ tồn nên cần ghi lại quyết định trong báo cáo trước khi triển khai.

Đơn COD chưa xác nhận không tự hủy theo timeout thanh toán. Đơn QR chưa trả tiền có hạn thanh toán cấu hình được, dự kiến 30 phút; khi hết hạn xử lý hủy và hoàn tồn cùng transaction. Khoá order và variant theo thứ tự ổn định, tránh hai tiến trình cùng hủy/trả tồn. Với chuyển khoản đến muộn sau hủy, ghi nhận khoản cần xử lý/hoàn tiền, không tự hồi sinh đơn đã hoàn tồn.

### 6.3. Luồng tạo đơn

1. Kiểm tra xác thực, accountStatus, quyền mua hàng và CSRF.
2. Kiểm tra Idempotency-Key theo user và fingerprint request trước khi kiểm tra giỏ rỗng, để retry vẫn nhận lại đơn đã tạo.
3. Chụp dữ liệu giỏ Session và version, kiểm tra địa chỉ/điện thoại/phương thức thanh toán và quoteToken.
4. Trong transaction: nhận quyền xử lý key bằng unique constraint; khóa các variant theo thứ tự ID, kiểm tra trạng thái catalog và đủ tồn; kiểm tra coupon dưới khóa phù hợp.
5. Tính lại tiền phía server; nếu quote thay đổi thì rollback và yêu cầu khách xác nhận lại.
6. Lưu order, order items snapshot, trừ tồn, inventory movements, coupon redemption, payment, history, outbox mail và kết quả idempotency trong cùng transaction.
7. Commit xong mới xóa phần giỏ đã đặt và invalidate quote. Đồng bộ thao tác giỏ/checkout trong cùng Session, chống double click từ hai tab; không xóa những mặt hàng mới được thêm sau snapshot.
8. Worker lấy email_outbox sau commit để gửi mail. SMTP lỗi không rollback đơn đã commit; ghi lỗi và retry có giới hạn/backoff, cho admin gửi lại.
9. Trả orderId/orderCode, tổng tiền và trạng thái thanh toán. React mở trang thành công theo ID/code và tải đơn từ API, không phụ thuộc router state.

Mất response sau commit: client retry cùng key sẽ nhận lại cùng đơn, không trừ kho/gửi thêm sự kiện mail. Cùng key khác request phải trả 409. Hạn lưu key đề xuất tối thiểu 24 giờ. Chống gửi mail lặp bằng eventKey; SMTP có thể nhận thư rồi kết nối mất trước khi xác nhận, nên không hứa bảo đảm “exactly once” tuyệt đối ở nhà cung cấp email.

### 6.4. Trạng thái đơn

Luồng chính: PENDING_CONFIRMATION → CONFIRMED → SHIPPING → COMPLETED. PENDING_CONFIRMATION và CONFIRMED có thể → CANCELLED theo quyền. Không cho nhảy tùy ý bằng dropdown.

| Thao tác | Quyền và điều kiện đề xuất |
|---|---|
| Khách hủy | Chỉ đơn của mình, PENDING_CONFIRMATION; yêu cầu lý do |
| Admin hủy | PENDING_CONFIRMATION hoặc CONFIRMED; ghi lý do |
| Chuyển sang CONFIRMED | Admin; QR phải PAID, COD có thể UNPAID |
| Chuyển sang SHIPPING | Admin; từ CONFIRMED, có thông tin giao dự kiến phù hợp |
| Hoàn thành | Admin; từ SHIPPING, xác nhận thu COD nếu chưa PAID |
| Đơn SHIPPING/COMPLETED | Không hủy theo luồng thông thường; trả hàng là quy trình riêng chưa có màn hình nghiệp vụ hiện tại |
| Đơn đã thanh toán bị hủy | Hoàn tồn một lần; payment sang REFUND_PENDING; theo dõi refund đến khi có bằng chứng hoàn tiền |

Server trả allowedActions để frontend bật đúng nút. Khách không được sửa status trực tiếp. Mọi chuyển trạng thái kiểm tra version/current state trong transaction và ghi history.

### 6.5. Admin sửa số lượng từng dòng

Đây là yêu cầu bắt buộc dễ bị bỏ sót. Đề xuất cho sửa ở PENDING_CONFIRMATION/CONFIRMED khi chưa thanh toán; từ chối sau SHIPPING/COMPLETED/CANCELLED hoặc đã PAID. Nếu giảng viên yêu cầu sửa đơn đã thanh toán, phải bổ sung nghiệp vụ điều chỉnh tiền riêng.

- Nhận số lượng nguyên dương và order version; số lượng 0 không được dùng để lách thao tác hủy đơn.
- Khóa order, đọc quantity cũ và tính delta. Tăng thì trừ thêm tồn, giảm thì hoàn phần chênh lệch.
- Giữ unitPrice snapshot, không tự áp giá bán hiện tại vào đơn cũ.
- Tính lại lineTotal, subtotal, voucher và phí ship theo chính sách đã lưu tại lúc đặt. Khi giảm dưới điều kiện voucher thì báo rõ khoản giảm giá mất hiệu lực; không tạo thêm lượt sử dụng coupon.
- Hướng dẫn QR dựa tổng cũ phải hết hiệu lực; tăng payment revision, tạo lại hướng dẫn tham chiếu; nếu có provider phải xử lý payment attempt cũ theo API của họ.
- Lưu thay đổi, history/audit và thông báo khách cùng transaction/outbox. Version cũ trả 409 để admin tải lại dữ liệu.

### 6.6. QR và phương thức thanh toán

Đề xuất hoàn thiện lựa chọn QR bằng chuyển khoản ngân hàng có mã tham chiếu đơn, số tiền server tính, tài khoản nhận cấu hình ngoài source, hạn thanh toán và màn hình đối soát admin. Admin xác nhận bằng thông tin giao dịch thực; khách bấm “đã chuyển” không được tự đánh dấu PAID. Đây là luồng QR thủ công hoàn chỉnh có thể dùng cho bài tập, không được gọi là tích hợp cổng thanh toán tự động.

Nếu chọn tự động: bổ sung adapter nhà cung cấp, sandbox, webhook có kiểm tra chữ ký, amount/currency/order/reference, event deduplication và xử lý đến muộn. Return URL ở trình duyệt chỉ hiển thị kết quả truy vấn từ backend. Cần chọn nhà cung cấp và có credential trước khi chốt contract webhook. Không giả lập thành công rồi coi là thanh toán thật.

## 7. Hợp đồng API dự kiến

Base `/api/v1`; nguồn host/base URL qua môi trường. API dùng JSON, thành công trả DTO hoặc PageResponse; lỗi theo ProblemDetail với code, detail, fieldErrors, traceId. HTTP 400 input sai; 401 chưa đăng nhập; 403 thiếu quyền/CSRF; 404 không tồn tại/không thuộc quyền xem; 409 xung đột nghiệp vụ; 413 file quá lớn; 429 giới hạn tốc độ. Không trả stack trace.

Phân trang page từ 0, size mặc định 20/tối đa 100. Sort theo whitelist, luôn có tie-break ID. PageResponse gồm items, page, size, totalElements, totalPages. Không trả cấu trúc PageImpl nội bộ. Khoảng ngày lọc phải nêu timezone và biên bao gồm/loại trừ rõ ràng.

### 7.1. Công khai và xác thực

| Method | Path sau /api/v1 | Chức năng |
|---|---|---|
| GET | /categories | Danh mục hiển thị |
| GET | /catalog/attributes | Màu, size, gender, thông tin bộ lọc |
| GET | /products | q, categoryIds, gender, sizeIds, colorIds, minPrice, maxPrice, availability, sort, page, size |
| GET | /products/slug/{slug} | Chi tiết, gallery, variants và khả dụng |
| GET | /products/{id}/reviews | Đánh giá được hiển thị, phân trang |
| GET | /store/config | Phương thức thanh toán bật, policy phí, size guide, URL social công khai |
| GET | /pages/{slug} | Nội dung hỗ trợ/chính sách đã xuất bản |
| GET | /auth/csrf | CSRF token và tên header |
| POST | /auth/register | Đăng ký CUSTOMER và outbox email |
| POST | /auth/login | Xác thực Session |
| POST | /auth/logout | Hủy Session |
| GET | /auth/me | Người dùng và quyền hiện tại |
| POST | /auth/forgot-password | Khởi tạo email reset |
| POST | /auth/reset-password | Tiêu thụ token một lần |
| POST | /auth/accept-invitation | Đặt mật khẩu cho khách được admin tạo |
| POST | /newsletter/subscriptions | Đăng ký nhận tin |
| POST | /newsletter/confirm, /newsletter/unsubscribe | Xác nhận/hủy bằng token; GET link chỉ mở trang, tránh link scanner tự thay trạng thái |
| POST | /contact-messages | Gửi yêu cầu liên hệ, có rate limit |

OAuth dùng các endpoint redirect/callback riêng của Spring Security, không giả làm API JSON login thông thường; provider chỉ bật khi đã cấu hình đúng. Request OAuth là liên kết điều hướng browser.

### 7.2. Giỏ Session và checkout

| Method | Path | Quy tắc |
|---|---|---|
| GET | /cart | Trả giỏ, version, tổng, các cảnh báo unavailable/price changed |
| PUT | /cart/items/{variantId} | Đặt số lượng tuyệt đối và expectedCartVersion; frontend tính lượng mong muốn, server kiểm tra |
| DELETE | /cart/items/{variantId} | Xóa dòng, kiểm tra version |
| DELETE | /cart | Xóa giỏ |
| PUT / DELETE | /cart/coupon | Chọn/bỏ mã, tính lại báo giá |
| POST | /checkout/quote | Customer/Admin; thông tin nhận, paymentMethod, báo giá và quoteToken |
| POST | /orders | Customer/Admin; quoteToken, recipient, note, paymentMethod và Idempotency-Key |

Cart mutation trả giỏ đầy đủ mới; không tin product object/giá/tổng do frontend gửi. Một lần thêm nhanh phải xác định variant còn hàng thật; khi màu/size chưa rõ nên yêu cầu chọn thay vì âm thầm chọn tổ hợp không phù hợp.

### 7.3. Tài khoản khách hàng

| Method | Path | Chức năng |
|---|---|---|
| GET / PATCH | /me | Xem/sửa profile theo whitelist |
| POST | /me/password | Đổi mật khẩu có mật khẩu hiện tại |
| POST | /me/email-change, /me/email-change/confirm | Xác minh email mới, kiểm tra unique trước khi thay |
| GET | /me/orders | Đơn của chính mình, tìm mã/lọc trạng thái/phân trang |
| GET | /me/orders/{id} | Snapshot và history của đơn thuộc mình |
| POST | /me/orders/{id}/cancel | Hủy khi allowedActions cho phép |
| POST | /me/orders/{id}/reorder-preview | Đối chiếu variant/giá/tồn hiện tại, trả kết quả từng dòng |
| POST | /me/orders/{id}/reorder | Người dùng xác nhận preview, thêm vào giỏ với version/idempotency |
| GET | /me/orders/{id}/payment | Trạng thái và hướng dẫn QR nếu có |
| GET | /me/wishlist | Danh sách yêu thích |
| PUT / DELETE | /me/wishlist/{productId} | Thêm/bỏ idempotent |
| POST | /me/order-items/{id}/review | Đánh giá sau COMPLETED và thuộc mình |
| PATCH / DELETE | /me/reviews/{id} | Sửa/xóa đánh giá của mình theo policy |

Wishlist Guest có thể lưu tạm trong Session rồi gộp với wishlist tài khoản khi login; không tạo tài khoản ảo. Mua lại dùng giá/tồn hiện tại; dòng không mua được phải nêu lý do, không âm thầm thay màu/size.

### 7.4. Admin

| Nhóm endpoint | Hành vi |
|---|---|
| GET /admin/search | Tìm tổng hợp sản phẩm/đơn/khách theo q và giới hạn kết quả |
| GET/POST /admin/categories; GET/PATCH/DELETE /admin/categories/{id} | CRUD, lọc, ẩn/hiện và kiểm tra tham chiếu |
| GET/POST /admin/products; GET/PATCH/DELETE /admin/products/{id} | CRUD, draft/active/inactive và version |
| POST /admin/products/{id}/publish | Kiểm tra đủ dữ liệu/ảnh/biến thể trước publish |
| GET/POST /admin/products/{id}/variants; PATCH/DELETE /admin/variants/{id} | SKU và tổ hợp duy nhất, bảo vệ lịch sử |
| POST /admin/products/{id}/variants/batch | Nhận danh sách builder, validate toàn bộ, lưu all-or-nothing |
| POST /admin/variants/{id}/stock-adjustments | Điều chỉnh tồn bằng delta, reason, version và operation key |
| POST /admin/products/{id}/images; PATCH/DELETE /admin/product-images/{id} | Upload, thứ tự, ảnh chính và xóa |
| GET/POST/PATCH/DELETE /admin/colors và /admin/sizes theo id | Quản lý catalog thuộc tính chuẩn |
| GET/POST /admin/customers; GET/PATCH/DELETE /admin/customers/{id} | Danh sách, lời mời, profile, xóa có điều kiện |
| PATCH /admin/customers/{id}/status | Khóa/mở và thu hồi phiên |
| POST /admin/customers/{id}/password-reset | Gửi email thực, không toast thành công giả |
| GET /admin/orders; GET /admin/orders/{id} | Bộ lọc mã/khách/status/payment/date, sort ngày giảm dần |
| PATCH /admin/orders/{id}/items/{itemId} | Sửa số lượng và tính lại tồn/tiền trong transaction |
| POST /admin/orders/{id}/transitions | Thay trạng thái theo state machine, reason/version |
| POST /admin/payments/{id}/confirm | Đối soát QR/COD theo quyền, có reference và audit |
| POST /admin/payments/{id}/refunds; POST /admin/refunds/{id}/confirm | Khởi tạo/ghi nhận hoàn tiền đã thực hiện |
| GET/POST/PATCH /admin/coupons theo id | Quản lý voucher và hạn mức |
| GET/PATCH /admin/reviews theo id | Duyệt/ẩn đánh giá, lưu lý do |
| GET/PATCH /admin/contact-messages theo id | Tiếp nhận yêu cầu liên hệ |
| GET/POST/PATCH /admin/pages theo id | Soạn/xuất bản nội dung cần thiết |
| GET /admin/dashboard | KPI, doanh thu ngày, top sản phẩm, đơn gần đây |
| GET /admin/exports/customers, /orders, /dashboard | Xuất CSV UTF-8 theo bộ lọc; nếu chọn XLSX thì bổ sung thư viện phù hợp |
| GET /admin/orders/{id}/document.pdf | Phiếu đơn hàng có tiếng Việt; không tuyên bố là hóa đơn điện tử thuế |
| GET /admin/email-deliveries; POST /admin/email-deliveries/{id}/retry | Theo dõi và gửi lại thư thất bại |

Các endpoint trên là inventory để chốt OpenAPI, chưa phải cam kết code đã có. Những chức năng cần màn hình bổ sung nhỏ như wishlist, đổi mật khẩu, review dialog, đối soát QR, voucher và sửa số lượng đơn phải có cả kế hoạch frontend; chỉ có API chưa đủ nghiệm thu.

## 8. Upload, email, nội dung và báo cáo

### Upload

Giữ giới hạn hiện tại 8 MB mỗi ảnh; PNG/JPEG/WebP. Kiểm tra MIME và khả năng giải mã ảnh, giới hạn kích thước pixel/số file, tên lưu ngẫu nhiên, chống đường dẫn traversal. Không nhận file executable/SVG không được xử lý. Lưu file ngoài thư mục source, DB giữ storageKey; response dựng URL theo cấu hình.

File storage và DB không cùng transaction: tải vào khu tạm, validate rồi liên kết; dọn file mồ côi có lịch và không xóa file đang được đơn hàng tham chiếu. Ảnh snapshot đơn phải vẫn xem được khi admin thay ảnh sản phẩm. Local disk đủ cho demo một máy; storage adapter cho phép chuyển sang dịch vụ bên ngoài sau này.

### Email

Template tối thiểu: đăng ký thành công, xác nhận đơn, reset/đổi email, lời mời đặt mật khẩu; thêm cập nhật/hủy đơn và newsletter confirmation khi triển khai tương ứng. SMTP host/port/user/password/from qua môi trường. Có chế độ test không gửi tới khách thật, nhưng nghiệm thu mail thật cần tài khoản SMTP được cung cấp.

Không gửi mail trong transaction SQL dài. Outbox cùng transaction user/order giúp lỗi SMTP không mất sự kiện. Retry có backoff, giới hạn lần và trạng thái FAILED rõ ràng. Không đưa mật khẩu, token rõ hoặc dữ liệu nhạy cảm vào log.

### Dashboard và xuất dữ liệu

- Đề xuất doanh thu = tổng tiền hàng sau giảm giá của đơn COMPLETED và PAID, không gồm phí ship; hoàn tiền đã xác nhận trừ vào số liệu tương ứng và phải ghi rõ cách phân bổ theo ngày báo cáo.
- Tách “giá trị đơn đang xử lý” khỏi “doanh thu”. Không lấy tổng mọi đơn trừ đơn hủy làm doanh thu thực.
- Top sản phẩm = tổng quantity đủ điều kiện theo khoảng ngày, không có số cứng.
- So sánh với kỳ trước cùng độ dài; mẫu số 0 trả dữ liệu phù hợp và UI hiển thị dấu gạch/“chưa có dữ liệu”, không bịa phần trăm.
- Export dùng cùng bộ lọc và quyền như bảng, có giới hạn kích thước để tránh truy vấn không giới hạn; CSV xử lý công thức bắt đầu bằng =/+/-/@ và encoding tiếng Việt.
- PDF giữ snapshot đơn, tổng tiền, phương thức/trạng thái thanh toán. Cần font Unicode và kiểm tra nội dung/trình bày khi thực sự tạo.

### Nội dung phụ trợ

Các trang hỗ trợ, mua hàng, đổi trả, FAQ, giới thiệu, chính sách, điều khoản, tuyển dụng và bảng size dùng nội dung được chủ dự án cung cấp/xác nhận. Social footer cần URL thật. Không phát sinh dữ liệu doanh nghiệp, SLA “15 phút”, thời hạn đổi trả hoặc bảo hành từ suy đoán; hiện nội dung đổi size 14 ngày và 30 ngày đang không nhất quán, cần thống nhất trước nghiệm thu. Dữ liệu địa chỉ cần nguồn cập nhật được chọn trước khi chuẩn hóa; không khóa schema vào danh sách tỉnh/quận cũ đang viết cứng.

## 9. Kế hoạch tích hợp frontend

1. Tạo lớp HTTP dùng VITE_API_URL, cookie credentials, CSRF, error mapping, timeout/abort. Chỉ retry tự động request an toàn; mutation phải có idempotency rõ ràng.
2. Tạo services theo auth/catalog/cart/orders/admin và phần mở rộng, không gọi fetch trực tiếp trong page.
3. Tạo types/DTO và mapper: ProductSummary, ProductDetail, ProductVariant, Category, User, CartResponse, CheckoutQuote, OrderSummary, OrderDetail, Payment, Review, PageResponse, ApiError.
4. Chuyển Product.category sang object/id; loại imageIndex khỏi contract thật; chuyển unavailableSizes sang khả dụng theo variant; tách badge và lifecycleStatus.
5. Query keys chứa filter/page/user scope; logout/đổi người dùng xóa cache dữ liệu cá nhân. Invalidate giỏ, tồn, đơn, dashboard khi mutation liên quan thành công.
6. Bổ sung AuthProvider/route guard; server vẫn là nơi thực thi phân quyền. Login quay lại checkout sau khi giữ giỏ Guest.
7. CartProvider trở thành lớp tương thích với cart query và actions; dùng một nguồn giỏ từ server cho header, danh sách, chi tiết và checkout.
8. Nối đúng NeumorphicAuth đang được route dùng. Bổ sung phone/address/confirmPassword theo tài liệu, không tạo thêm form trùng.
9. ProductVariantBuilder nâng state/callback để form cha gửi payload đầy đủ; SKU hiển thị chỉ là dự kiến, server kiểm tra và trả SKU cuối cùng.
10. Trang success nhận order ID/code qua URL; hỗ trợ reload, direct visit hợp lệ và từ chối đơn không thuộc tài khoản.
11. Bổ sung các route/modal còn thiếu cho wishlist, reset/đổi mật khẩu, đánh giá, trang nội dung và quản trị mở rộng; tái dùng component đang có.
12. Thay toàn bộ mock nghiệp vụ đang render sau khi chức năng tương ứng có API; tách formatPrice khỏi frontend/src/data/products.ts. Không fallback âm thầm về mock khi API lỗi.
13. Mỗi luồng có loading, empty, field error, network error, unauthorized, forbidden, conflict, unavailable và disabled phù hợp. Hết session khi submit phải giữ dữ liệu nhập cần thiết và hướng dẫn đăng nhập lại.

Hero, video, mô hình 3D, animation và nội dung thiết kế cố định có thể giữ dạng asset. Backend không cần API riêng cho mọi thành phần thị giác.

## 10. Các giai đoạn triển khai và điều kiện kết thúc

Ước lượng dưới đây là effort dự kiến cho một người quen stack, gồm cả tích hợp và kiểm thử từng nhóm chức năng; không phải deadline cam kết, chưa tính thời gian chờ SMTP/OAuth/ngân hàng, sửa yêu cầu hay môi trường lỗi.

| Giai đoạn | Công việc chính | Điều kiện đạt | Effort dự kiến |
|---|---|---|---|
| 0 | Chốt decision log, contract DTO/API, ERD, trạng thái, MariaDB local/cloud, dependency matrix | Không còn mâu thuẫn Session/giá/variant/xóa; có tiêu chí nghiệm thu | 1–2 ngày |
| 1 | Khởi tạo backend, Maven Wrapper, cấu hình môi trường, migration, seed dev, lỗi chuẩn, OpenAPI | Máy sạch khởi tạo DB và chạy được, không có secret trong Git | 1–2 ngày |
| 2 | Role/user, Session/CSRF, register/login/logout/me, email outbox; nối form thật | Guest giữ giỏ khi login; Admin bị bảo vệ; mail đăng ký chạy | 2–4 ngày |
| 3 | Category/product/color/size/variant/image; admin CRUD và storefront query | Tạo mẫu giày từ admin rồi xem/chọn đúng biến thể trên storefront | 3–5 ngày |
| 4 | Cart Session, pricing, voucher, quote, phí ship; nối giỏ/checkout | Reload không mất giỏ trong phiên; cart và checkout cùng tổng | 2–4 ngày |
| 5 | Tạo đơn COD, transaction, khóa tồn, idempotency, mail; success/history | Mua thật từ giỏ đến đơn, không oversell/đơn trùng, lỗi không mất giỏ | 3–5 ngày |
| 6 | Admin sửa quantity, trạng thái, hủy, mua lại; khách hàng CRUD/khóa/reset | Đủ F10–F16 theo phạm vi, có test ràng buộc và concurrent update | 3–4 ngày |
| 7 | QR/đối soát/hoàn tiền, quên/đổi mật khẩu/email, OAuth theo credential | Mỗi luồng có success/failure/timeout; không xác nhận thanh toán từ client | 3–6 ngày cộng thời gian bên ngoài |
| 8 | Wishlist/review/newsletter/content/contact, dashboard/search/export/PDF | Mọi nút thuộc phạm vi có hành vi thật và dữ liệu lưu đúng | 3–5 ngày |
| 9 | E2E, regression, MariaDB concurrency, tài liệu chạy/backup, đối chiếu báo cáo | Toàn bộ checklist nghiệm thu đạt, có bằng chứng test | 2–4 ngày |

Tổng effort tham khảo: 23–41 ngày công. Nhóm chia chức năng sau khi contract chung ổn định, triển khai các lớp trong package tầng dùng chung; không cộng cơ học số người để suy ra thời gian thực tế. Cần dự phòng cho tích hợp, review và dịch vụ ngoài.

Mỗi giai đoạn phải tích hợp màn hình tương ứng và demo luồng hoàn chỉnh. Không để tất cả API làm xong rồi cuối kỳ mới nối React.

## 11. Kế hoạch kiểm thử

| Nhóm | Trường hợp phải có |
|---|---|
| Xác thực | Email khác hoa/thường trùng; input sai; mật khẩu hash; sai login; Guest gọi admin; Customer gọi admin; khóa user có phiên đang hoạt động; reset token hết hạn/dùng lại |
| Session | Hai trình duyệt có hai giỏ; refresh; login đổi session ID giữ giỏ; logout; timeout; CSRF thiếu/sai; origin không được phép; hai tab cùng sửa |
| Catalog | SKU/tổ hợp trùng; publish thiếu variant/ảnh; lọc màu+size cùng variant; product inactive; sort/pagination ổn định; slug trùng |
| Xóa | Category còn sản phẩm; variant/product đã vào đơn; khách có đơn kể cả CANCELLED; cạnh tranh tạo tham chiếu trong lúc xóa |
| Pricing | Ngưỡng miễn phí ngay dưới/bằng/trên; voucher hết hạn/hết lượt; làm tròn; giảm vượt subtotal; cart đổi sau quote; giá đổi trước submit |
| Checkout | Giỏ rỗng; variant không còn; số lượng sai; thiếu tồn; 2 khách mua đôi cuối; lỗi lưu dòng giữa chừng rollback toàn bộ |
| Retry | Double click cùng key; timeout sau commit rồi retry; cùng key khác payload; hai key cùng checkout version không mua hai lần |
| Đơn admin | Tăng/giảm quantity, chênh tồn đúng, giữ giá snapshot; version cũ; sửa sai trạng thái; recalculation coupon/ship; hoàn tồn một lần |
| Ownership | Đoán ID đơn/đánh giá/payment/PDF; không truy cập dữ liệu tài khoản khác; userId client không ghi đè principal |
| Thanh toán | COD nhận tiền; QR đối soát sai số tiền; event trùng; callback giả nếu có provider; trả tiền đến muộn sau hủy; race giữa thanh toán và timeout; refund lặp |
| Email | SMTP down không mất user/order; outbox retry; reset/invite đúng recipient; không gửi trước commit |
| Engagement | Wishlist trùng/gộp Guest; review không mua/chưa hoàn thành; newsletter duplicate/unsubscribe; contact spam limit |
| File/report | File giả MIME/quá lớn/path traversal; ảnh còn dùng trong snapshot; export đúng filter/quyền; tiếng Việt PDF; CSV formula injection; KPI không gồm đơn sai điều kiện |

Unit test cho quy tắc giá/trạng thái/validation; integration test cho repository, transaction, Security và API; E2E cho luồng React. Integration quan trọng phải dùng MariaDB test database độc lập vì H2 không chứng minh được hành vi lock, collation, unique và cú pháp MariaDB. Nếu có Docker có thể chọn Testcontainers; không bắt buộc cài Docker chỉ để theo kế hoạch này. Không dùng database chứa dữ liệu thật để chạy test reset schema.

Dataset dev tối thiểu: các vai trò, danh mục, màu/size, sản phẩm draft/active/inactive, variant còn/hết/ít tồn, coupon hợp lệ/hết hạn/hết lượt, đơn đủ trạng thái, khách chưa/có đơn. Seed không tự chạy lại phá dữ liệu; tài khoản admin khởi tạo qua cấu hình dev an toàn, không mật khẩu mặc định commit vào source.

## 12. Tiêu chí nghiệm thu toàn bộ

- Dữ liệu sản phẩm/khách/đơn/catalog/dashboard đang hiển thị lấy từ backend; API lỗi hiển thị lỗi thực.
- Guest duyệt/chọn variant/thêm/sửa/xóa giỏ và refresh được trong phiên; login vẫn giữ giỏ.
- Đăng ký tạo account và gửi email; đăng nhập/đăng xuất/khóa/reset đổi trạng thái thực.
- Checkout dùng tổng server, tạo đơn MariaDB đúng, snapshot đúng, gửi email và dọn giỏ đúng thời điểm.
- Khách xem được đơn của mình, hủy theo rule, mua lại theo giá/tồn hiện tại, review có xác thực mua hàng.
- Admin CRUD và xóa theo ràng buộc đề tài; sửa quantity trong đơn tính lại giá và tồn chính xác.
- SKU không trùng, không âm tồn, không oversell khi chạy đồng thời; không đơn trùng khi retry.
- Wishlist/voucher/QR/newsletter/report/export/PDF và các liên kết/chức năng phụ trợ trong phạm vi đều có hành vi hoàn chỉnh.
- Tích hợp phụ thuộc OAuth/SMTP/ngân hàng chỉ đánh dấu hoàn thành sau khi kiểm chứng với cấu hình thật hoặc sandbox được mô tả rõ.
- Không lộ mật khẩu/hash/credential; không có request client được quyền tự đặt userId, role, giá hoặc PAID.
- Có hướng dẫn cấu hình MariaDB, chạy hai ứng dụng, seed/test, email, storage, backup/restore và kịch bản demo.
- Báo cáo/ERD/use case cập nhật đúng thiết kế đã thực hiện; không trình bày kế hoạch như kết quả đã hoàn thành.

## 13. Quyết định còn cần chốt trước các giai đoạn liên quan

| Quyết định | Phương án đề xuất | Thời điểm cần |
|---|---|---|
| Java/Boot cụ thể | Đã chốt Java 21, Boot 3.5.16 và dependencies trong pom.xml | Đã cấu hình 20/10/2026; chưa hiện thực ứng dụng |
| MariaDB | Database riêng cho SOLEVA và DB test riêng; xác nhận host/port/TLS/account | Trước migration |
| Trừ tồn | Trừ ngay tạo đơn, hoàn khi hủy, QR có timeout | Trước giai đoạn 4–5 |
| Chính sách sửa đơn | Trước giao hàng và chưa PAID; giữ unitPrice, tính lại coupon/ship snapshot | Trước giai đoạn 5–6 |
| Giá và phí | VND, giá chung theo Product, phí hiện tại đưa vào cấu hình | Trước quote/pricing |
| QR | Chuyển khoản có đối soát admin; tự động nếu chọn provider và có credential | Trước giai đoạn 7 |
| OAuth | Facebook/LinkedIn/X theo nút hiện có; cần app registration và callback URL | Trước triển khai từng provider |
| SMTP | Chọn nhà cung cấp/from address và test mailbox | Trước nghiệm thu email |
| Địa chỉ/chính sách | Chọn nguồn địa chỉ và nội dung chính thức, thống nhất đổi trả/bảo hành | Trước hoàn thiện form/content |
| Triển khai | Local trước; nếu deploy ưu tiên cùng origin cho frontend/API | Trước cấu hình production |
| Lịch và phân công | Chưa có deadline/số ngày làm thực tế được cung cấp | Khi lập lịch nhóm |

Không cần dừng thiết kế các chức năng độc lập để chờ tất cả thông tin ngoài hệ thống. Tuy nhiên không được tự tạo credential, tự xác nhận tiền hoặc công bố nội dung doanh nghiệp khi thiếu dữ liệu.

## 14. Hồ sơ bàn giao dự kiến khi thực hiện

Backend source và Maven Wrapper; migration/seed riêng; OpenAPI; sơ đồ ERD và state machine cập nhật; API collection; bộ test và kết quả chạy; tài liệu môi trường/chạy/demo; hướng dẫn backup/restore; bảng ánh xạ F01–F16/BR01–BR10 sang endpoint và test case.

Giữ kế hoạch này ở gốc repository vì `.gitignore` hiện bỏ qua toàn bộ `docs/`. Khi triển khai cần điều chỉnh quy tắc ignore có chọn lọc để theo dõi các tài liệu kỹ thuật cần bàn giao, cho phép file mẫu môi trường không chứa secret và Maven Wrapper nếu quy tắc bỏ qua JAR ảnh hưởng. Không thay đổi các quy tắc ignore trong đợt chỉ lập kế hoạch này.
