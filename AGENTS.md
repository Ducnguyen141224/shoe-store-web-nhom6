# Hướng dẫn làm việc cho AI

Đây là dự án website thương mại điện tử bán giày dép.

Dự án được chia thành hai ứng dụng độc lập:

- Hệ thống máy chủ: Spring Boot.
- Giao diện: React và Vite.

## Cấu trúc repository

- `frontend/`: ứng dụng React và Vite; chạy các lệnh npm trong thư mục này.
- `backend/`: khung project Java Maven, Java 21, package gốc `iuh.fit.soleva`; đã khai báo dependencies Spring Boot 3.5.16, MariaDB và thư viện theo kế hoạch. Các package vẫn trống, chưa có class khởi động/API. Cấu hình kết nối mẫu nằm trong `src/main/resources/application.properties` và lấy thông tin nhạy cảm từ biến môi trường. `mvn verify` kiểm tra khung; bỏ `spring-boot.repackage.skip` khi thêm main class để đóng gói executable JAR.
- Hai ứng dụng dùng chung repository Git; tài liệu chung nằm trong `docs/`, báo cáo Word trong `docs/reports/`. `README.md` và hướng dẫn cho AI vẫn nằm ở thư mục gốc.

Backend tổ chức theo tầng trong package gốc `iuh.fit.soleva`:

- `core`: entity, DTO, model và các tầng service/repository.
- `infrastructure`: cấu hình, bảo mật, email, lưu file và mapper.
- `presentation`: REST controller và xử lý lỗi HTTP.

Các chức năng sản phẩm, giỏ hàng, tài khoản, đơn hàng dùng chung các package theo tầng; không tạo package cấp gốc riêng cho từng chức năng. Chỉ bổ sung package con khi có nhu cầu thực tế. Controller gọi service; service xử lý nghiệp vụ và transaction rồi dùng repository. React là ứng dụng giao diện phía client; backend cung cấp REST API bằng Spring MVC, không tạo GUI Java hay View Thymeleaf.

## Công nghệ giao diện

Sử dụng:

- React.
- React Router.
- Vite.
- TypeScript.
- Tailwind CSS.
- shadcn/ui.
- Lucide React.
- React Hook Form.
- Zod.
- TanStack Query.
- Fetch API hoặc Axios.

Không sử dụng:

- Thymeleaf cho giao diện mới.
- jQuery.
- JavaScript thuần để xây dựng thành phần giao diện.
- Vue.
- Angular.

## Công nghệ máy chủ

- Java.
- Spring Boot.
- Spring Security.
- Spring Data JPA.
- Hibernate.
- MariaDB.

Hệ thống máy chủ cung cấp API REST cho giao diện.

Giao diện không được truy cập cơ sở dữ liệu trực tiếp.

## Nguyên tắc

Trước khi viết mã:

1. Đọc toàn bộ cấu trúc giao diện hiện tại.
2. Đọc API máy chủ có liên quan.
3. Kiểm tra kiểu dữ liệu TypeScript.
4. Kiểm tra thành phần đã tồn tại trước khi tạo thành phần mới.
5. Không tạo thành phần trùng lặp.
6. Không viết cứng URL API.
7. Không viết cứng dữ liệu nếu API đã tồn tại.
8. Tách biệt giao diện, logic nghiệp vụ và lớp truy cập API.
