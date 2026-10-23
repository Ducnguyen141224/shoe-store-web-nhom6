# Backend SOLEVA — Java 21 / Spring Boot

Project Java Maven dùng Java 21, package gốc `iuh.fit.soleva`.

- Group ID: `iuh.fit`.
- Artifact ID: `soleva-backend`.
- Version: `0.0.1-SNAPSHOT`.

Backend đã có Spring Boot 3.5.16, Maven Wrapper, Spring Security Session/CSRF, JPA, Flyway, SQL Server driver và profile H2 local. Đã hiện thực API giỏ, coupon, wishlist, newsletter/liên hệ; kèm tài khoản, catalog và checkout COD để chạy luồng tích hợp. Xem [hướng dẫn IntelliJ và API](RUN_IN_INTELLIJ.md).

Chạy `SolevaApplication.main()` với JDK 21, working directory là `backend/`. Profile mặc định `local` chỉ lắng nghe `127.0.0.1:8080`, dùng H2 file tại `backend/target/local-db/` và có dữ liệu mẫu riêng. Dùng `sqlserver` cùng biến môi trường để chạy với SQL Server; dữ liệu mẫu không được áp dụng vào SQL Server.

```powershell
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

Khi backend đã chạy, mở terminal thứ hai trong `backend/` để kiểm tra luồng mua hàng thật qua HTTP:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\smoke-test.ps1
```

Script tạo tài khoản, đơn COD và trừ tồn trong database đang chọn. Chỉ chạy trên database local/test.

## Mở bằng IntelliJ IDEA

Mở `backend/pom.xml` và chọn mở dưới dạng project Maven, hoặc liên kết file này trong cửa sổ Maven của repository hiện có. Chọn Project SDK là JDK 21. Source root là `src/main/java`; test source root là `src/test/java`.

## Cấu trúc

```text
backend/
  pom.xml
  src/
    main/
      java/iuh/fit/soleva/
        core/
          dto/
          entity/
          model/
          repository/
          service/
        infrastructure/
          config/
          security/
          mail/
          storage/
          mapper/
        presentation/
          controller/
          exception/
      resources/
    test/
      java/iuh/fit/soleva/
      resources/
```

Backend dùng ba nhóm package theo tầng, gần cấu trúc học trên lớp. Model giỏ thuần Java vẫn có thể chạy riêng bằng `SessionCartDemo` trong thư mục test.

| Package | Trách nhiệm khi hiện thực |
|---|---|
| `core.entity` | Entity JPA như User, Product, ProductVariant, Order và OrderItem |
| `core.dto` | Request/response của tài khoản, catalog, giỏ và đơn hàng |
| `core.model` | Model không ánh xạ database, ví dụ Cart/CartItem lưu trong HttpSession |
| `core.repository` | Interface Spring Data JPA truy cập SQL Server |
| `core.service` | Validation nghiệp vụ, tính tiền, tồn kho, đặt hàng và transaction |
| `infrastructure.config` | Cấu hình ứng dụng, DataSource theo môi trường, CORS và các bean dùng chung |
| `infrastructure.security` | Spring Security, xác thực Session, CSRF và phân quyền |
| `infrastructure.mail` | Adapter SMTP/worker gửi email sau commit |
| `infrastructure.storage` | Lưu, đọc và dọn ảnh/tệp theo cấu hình |
| `infrastructure.mapper` | Chuyển đổi entity/model và DTO; không xử lý nghiệp vụ |
| `presentation.controller` | REST controller nhận request, gọi service và trả response |
| `presentation.exception` | Chuyển exception/validation/security error sang lỗi HTTP thống nhất |

Nhóm vẫn phân công theo chức năng, các lớp đặt trong package tầng chung. `CatalogController`, `CartController`, `CheckoutController` thuộc `presentation.controller`; các service nghiệp vụ nằm trong `core.service`. Controller không trả entity JPA trực tiếp.

Luồng dự kiến: React -> REST controller -> service -> repository -> SQL Server. React đảm nhiệm giao diện phía client; Spring MVC REST API trả JSON. Đây là kiến trúc phân lớp với frontend riêng, không có bước Spring ViewResolver render trang React. Trong báo cáo ghi rõ “React kết hợp Spring MVC REST API, backend tổ chức theo tầng”.

`core.repository` là tầng truy cập dữ liệu duy nhất cho JPA; không tạo thêm `infrastructure.persistence` để lặp lại CRUD. Spring Boot quản lý DataSource/EntityManager khi hiện thực, không cần lớp tự mở kết nối hoặc `persistence.xml` cho khung này. Giỏ Session dùng `core.model`, không có repository JPA hay bảng cart. Các thư mục `gui`, `demo`, `util` sẽ chỉ được xem xét khi có nhu cầu phù hợp với ứng dụng.

Cấu trúc source/resources tuân theo quy ước Maven. Chạy `mvnw.cmd test` trong `backend/` để kiểm tra model và API. Trên nhánh `onhnam`, frontend nằm ở thư mục gốc repository. Các tài liệu kế hoạch toàn nhóm được quản lý trên nhánh `main`, không phải danh sách chức năng đã hoàn thành trong backend này.
