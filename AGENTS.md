# Hướng dẫn làm việc cho AI

Đây là dự án website thương mại điện tử bán giày dép.

Dự án được chia thành hai ứng dụng độc lập:

- Hệ thống máy chủ: Spring Boot.
- Giao diện: React và Vite.

## Cấu trúc repository

- Trên nhánh `onhnam`, ứng dụng React và Vite nằm tại thư mục gốc (`src/`, `public/`, `package.json`); chạy các lệnh npm ở thư mục gốc. Không tạo thêm ứng dụng giao diện trùng lặp trong `frontend/`.
- `backend/`: Spring Boot/Maven, Java 21, package gốc `iuh.fit.soleva`; có API Session cart, coupon, wishlist, engagement và nền tảng auth/catalog/checkout COD. Profile `local` dùng H2 để chạy thử; profile `sqlserver` dùng Microsoft SQL Server. Xem `backend/RUN_IN_INTELLIJ.md`.
- Hai ứng dụng dùng chung repository Git; hướng dẫn và tài liệu chung nằm ở thư mục gốc.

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
- Microsoft SQL Server.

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
