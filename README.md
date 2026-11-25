# Dự án SOLEVA

**Bản tích hợp 25/10/2026:** catalog → giỏ Session → checkout/đơn hàng → thu/hoàn tiền và các màn quản trị đã nối API. Xem [hướng dẫn backend](backend/README.md) để cập nhật database và cấu hình.

Website thương mại điện tử bán giày được tổ chức thành hai thư mục ứng dụng trong cùng repository Git:

- `frontend/`: giao diện React, Vite và TypeScript hiện có.
- `backend/`: Java 21, Spring Boot 3.5.16, package gốc `iuh.fit.soleva`; đã có API tài khoản, phân quyền và email theo cấu trúc tầng.

## Chạy frontend

Từ thư mục gốc của repository:

```bash
cd frontend
npm install
npm run dev
```

Các lệnh kiểm tra chạy trong `frontend/`:

```bash
npm run typecheck
npm run lint
npm run build
```

Nếu đang ở thư mục gốc, có thể chạy `npm --prefix frontend run dev`. Bản build frontend được tạo trong `frontend/dist/`.

## Cấu trúc chính

```text
frontend/
  package.json         # Dependencies và lệnh chạy frontend
  vite.config.ts       # Cấu hình Vite
  src/
    App.tsx            # Toàn bộ tuyến đường của ứng dụng
    main.tsx           # Điểm khởi động React
    pages/             # Các màn hình cửa hàng và quản trị
    components/        # Thành phần giao diện dùng lại
    data/              # Dữ liệu minh họa hiện tại
    types/             # Kiểu dữ liệu TypeScript
    lib/               # Hàm tiện ích
    index.css          # Kiểu dáng toàn ứng dụng
  public/
    images/            # Hình ảnh sản phẩm và chiến dịch
backend/
  pom.xml              # Cấu hình project Java Maven
  README.md            # Hướng dẫn mở project backend
  src/
    main/
      java/iuh/fit/soleva/
        core/              # Dữ liệu, service và repository
        infrastructure/    # Cấu hình, security, email, lưu file
        presentation/      # REST controller và lỗi HTTP
      resources/
    test/
      java/iuh/fit/soleva/
      resources/
AGENTS.md              # Hướng dẫn chung cho hai ứng dụng
docs/                 # Tài liệu, hướng dẫn và báo cáo Word
  BACKEND_PLAN.md      # Kế hoạch triển khai backend
  reports/             # Báo cáo V2, phân công và tài liệu AI
README.md              # Hướng dẫn chạy dự án
```

Tài liệu được tổng hợp tại [docs/README.md](docs/README.md).

## Định tuyến

Các tuyến đường được khai báo tập trung trong `frontend/src/App.tsx` bằng React Router. Khu vực cửa hàng dùng `StoreLayout`; khu vực quản trị dùng `AdminLayout`.

## Kết nối hệ thống máy chủ

Thành viên mới xem [hướng dẫn dựng SOLEVA trên máy riêng](docs/TEAM_SETUP.md) để import MariaDB, cấu hình email/Google và chạy hai ứng dụng theo đúng thứ tự.

Backend đã có Spring Boot và API REST cho tài khoản, phân quyền, hồ sơ, quản trị khách hàng và email. Cấu hình MariaDB dùng biến môi trường trong `backend/src/main/resources/application.properties`. Xem `backend/README.md` và `docs/backend/ACCOUNT_API.md` để chạy và tích hợp API; kế hoạch tổng thể nằm trong `docs/BACKEND_PLAN.md`.

Backend tổ chức theo tầng `core`, `infrastructure`, `presentation`, gần mẫu học trên lớp. Các thành viên vẫn phụ trách chức năng riêng, nhưng đặt lớp vào package tầng dùng chung. React đảm nhiệm giao diện phía client; backend sẽ cung cấp Spring MVC REST API trả JSON. Chi tiết nhiệm vụ nằm trong `docs/PHAN_CONG_NHOM_6.md` và bản Word cùng tên.

Frontend đã có `frontend/src/services` cho các API tài khoản. Sao chép `frontend/.env.example` thành `frontend/.env.local` trước khi chạy Vite. Bản mẫu dùng proxy cho `/api/v1`; khi triển khai độc lập, đặt `VITE_API_URL` và CORS theo môi trường. Ví dụ:

```env
VITE_API_URL=http://localhost:8080/api/v1
```

Thành phần giao diện lấy dữ liệu qua TanStack Query; không truy cập cơ sở dữ liệu trực tiếp từ giao diện. Dữ liệu minh họa trong `frontend/src/data` có thể được thay dần bằng lớp dịch vụ tương ứng mà không cần đổi cấu trúc trang.
