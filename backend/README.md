# Khung backend SOLEVA

Project Java Maven dùng Java 21, package gốc `iuh.fit.soleva`.

- Group ID: `iuh.fit`.
- Artifact ID: `soleva-backend`.
- Version: `0.0.1-SNAPSHOT`.

Hiện chỉ có `pom.xml`, cấu trúc package và các file `.gitkeep` để Git lưu thư mục trống. Chưa có file Java, class khởi động, API, cấu hình database, Spring Boot dependency hoặc Maven Wrapper. Backend chưa thể chạy như một ứng dụng web.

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

Khung dùng ba nhóm package theo tầng, gần cấu trúc học trên lớp. Mỗi package cuối chỉ có `.gitkeep`; chưa có class Java.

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

Nhóm vẫn phân công theo chức năng, nhưng các lớp được đặt trong package tầng chung. Ví dụ các lớp ProductController và OrderController đều thuộc `presentation.controller`, còn ProductService và OrderService thuộc `core.service`. Đây chỉ là ví dụ đặt tên để hướng dẫn; chưa tạo những lớp này.

Luồng dự kiến: React -> REST controller -> service -> repository -> SQL Server. React đảm nhiệm giao diện phía client; Spring MVC REST API trả JSON. Đây là kiến trúc phân lớp với frontend riêng, không có bước Spring ViewResolver render trang React. Trong báo cáo ghi rõ “React kết hợp Spring MVC REST API, backend tổ chức theo tầng”.

`core.repository` là tầng truy cập dữ liệu duy nhất cho JPA; không tạo thêm `infrastructure.persistence` để lặp lại CRUD. Spring Boot quản lý DataSource/EntityManager khi hiện thực, không cần lớp tự mở kết nối hoặc `persistence.xml` cho khung này. Giỏ Session dùng `core.model`, không có repository JPA hay bảng cart. Các thư mục `gui`, `demo`, `util` sẽ chỉ được xem xét khi có nhu cầu phù hợp với ứng dụng.

Cấu trúc source/resources tuân theo [quy ước Maven](https://maven.apache.org/guides/introduction/introduction-to-the-standard-directory-layout.html). Khi có Maven, chạy `mvn validate` trong thư mục `backend/` để kiểm tra cấu hình project. Spring Boot và các thư viện nghiệp vụ sẽ được bổ sung khi bắt đầu hiện thực theo `../BACKEND_PLAN.md`.
