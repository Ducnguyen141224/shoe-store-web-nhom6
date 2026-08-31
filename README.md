# Giao diện SOLEVA

Giao diện thương mại điện tử bán giày được xây bằng React, Vite và TypeScript.

## Chạy dự án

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
```

## Định tuyến

Các tuyến đường được khai báo tập trung trong `src/App.tsx` bằng React Router. Khu vực cửa hàng dùng `StoreLayout`; khu vực quản trị dùng `AdminLayout`.

## Kết nối hệ thống máy chủ sau này

Hệ thống máy chủ Spring Boot nên cung cấp API REST. Khi tích hợp, tạo `src/services` cho các hàm gọi API và dùng biến môi trường `VITE_API_URL` thay vì viết cứng URL:

```env
VITE_API_URL=http://localhost:8080/api
```

Thành phần giao diện lấy dữ liệu qua TanStack Query; không truy cập cơ sở dữ liệu trực tiếp từ giao diện. Dữ liệu minh họa trong `src/data` có thể được thay dần bằng lớp dịch vụ tương ứng mà không cần đổi cấu trúc trang.
