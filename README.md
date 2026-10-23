# SOLEVA - Giao diện và backend

Giao diện thương mại điện tử bán giày được xây bằng React, Vite và TypeScript.

- Trên nhánh `onhnam`, giao diện React, Vite và TypeScript nằm tại thư mục gốc (`src/`, `public/`, `package.json`).
- `backend/`: máy chủ Spring Boot/Maven, Java 21, package gốc `iuh.fit.soleva`; API giỏ Session, coupon, wishlist, newsletter/liên hệ và luồng thử auth/catalog/checkout COD.

## Chạy frontend

Từ thư mục gốc của repository:

```bash
npm install
npm run dev
```

Các lệnh kiểm tra:

```bash
npm run typecheck
npm run lint
npm run build
```

## Cấu trúc chính

```text
src/
  App.tsx              # Toàn bộ tuyến đường của ứng dụng
  main.tsx             # Điểm khởi động React
  pages/               # Các màn hình cửa hàng và quản trị
  components/          # Thành phần giao diện dùng lại
  data/                # Dữ liệu minh họa hiện tại
  types/               # Kiểu dữ liệu TypeScript
  lib/                 # Hàm tiện ích
  index.css            # Kiểu dáng toàn ứng dụng
public/
  images/               # Hình ảnh sản phẩm và chiến dịch
backend/
  pom.xml               # Spring Boot, Java 21
  src/main/             # Backend source và migration
  src/test/             # Unit test và API test
```

## Định tuyến

Các tuyến đường được khai báo tập trung trong `src/App.tsx` bằng React Router. Khu vực cửa hàng dùng `StoreLayout`; khu vực quản trị dùng `AdminLayout`.

## Chạy và kết nối hệ thống máy chủ

Mở `backend/pom.xml` trong IntelliJ với JDK 21 rồi chạy `SolevaApplication.main()`, đặt working directory là thư mục `backend`. Profile mặc định `local` dùng H2 và dữ liệu mẫu; `sqlserver` lấy kết nối qua biến môi trường. Hướng dẫn chạy và API nằm trong [backend/RUN_IN_INTELLIJ.md](backend/RUN_IN_INTELLIJ.md).

Backend tổ chức theo tầng `core`, `infrastructure`, `presentation`. Các thành viên phụ trách chức năng riêng, đặt lớp vào package tầng dùng chung. React đảm nhiệm giao diện phía client; backend cung cấp Spring MVC REST API trả JSON.

Chạy kiểm thử backend từ thư mục `backend`:

```powershell
.\mvnw.cmd test
```

Backend đã cung cấp REST API; giao diện hiện vẫn dùng dữ liệu demo và chưa nối API. Khi tích hợp, tạo `src/services` cho các hàm gọi API và dùng biến môi trường `VITE_API_URL` thay vì viết cứng URL. Ví dụ cấu hình trong `.env.local` ở thư mục gốc:

```env
VITE_API_URL=http://localhost:8080/api/v1
```

Thành phần giao diện lấy dữ liệu qua TanStack Query; không truy cập cơ sở dữ liệu trực tiếp từ giao diện. Dữ liệu minh họa trong `src/data` có thể được thay dần bằng lớp dịch vụ tương ứng mà không cần đổi cấu trúc trang.
