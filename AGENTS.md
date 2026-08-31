# Hướng dẫn làm việc cho AI

Đây là dự án website thương mại điện tử bán giày dép.

Dự án được chia thành hai ứng dụng độc lập:

- Hệ thống máy chủ: Spring Boot.
- Giao diện: React và Vite.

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
