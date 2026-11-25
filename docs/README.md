# Tài liệu SOLEVA

## Báo cáo và phân công

- [Báo cáo đề tài V2](reports/BaoCao_LapTrinhWWW_Nhom6_BanGiayDep_V2.docx).
- [Đăng ký đề tài](reports/23648601_DangkyDetai_React_Vite.docx).
- Phân công nhóm: [Markdown](PHAN_CONG_NHOM_6.md), [Word](reports/PHAN_CONG_NHOM_6.docx).
- [Tóm tắt phần AI](reports/SOLEVA_AI_Tom_tat.docx).
- [Chức năng và mã nguồn AI](reports/SOLEVA_Chuc_nang_va_ma_nguon_AI.docx).

## Hướng dẫn kỹ thuật

- [Dựng dự án trên máy thành viên](TEAM_SETUP.md).
- [Kế hoạch backend](BACKEND_PLAN.md).
- [RAG và user tracking](AI_RAG_TRACKING.md).
- [API tài khoản](backend/ACCOUNT_API.md).
- [Cấu hình email, OTP và Google](backend/SOCIAL_AND_OTP_SETUP.md).
- [Cấu hình thanh toán](backend/PAYMENT_SETUP.md).
- [Chạy backend trong IntelliJ](backend/RUN_IN_INTELLIJ.md).
- [Tìm giày bằng ảnh](backend/ASSISTANT_IMAGE_SEARCH.md).

## Sản phẩm và giao diện

- [Mô tả sản phẩm](PRODUCT.md), [thiết kế chung](DESIGN.md).
- Giao diện: [thiết kế](frontend/DESIGN.md), [mô tả](frontend/PRODUCT.md), [trang chủ](frontend/HOME_REDESIGN.md).

## Database

Các file SQL được giữ ở thư mục backend để thuận tiện import:

- [Schema MariaDB tích hợp](../backend/database/soleva_mariadb_updated.sql).
- [Script bổ sung tính năng](../backend/database/soleva_mariadb_feature_upgrade.sql).
- [Dữ liệu cửa hàng mẫu](../backend/database/soleva_store_data.sql): yêu cầu schema tích hợp V5; chọn database đích và đọc hướng dẫn đầu file trước khi chạy.
- [Bộ dữ liệu catalog 200 sản phẩm](../output/catalog-200/README.txt).

`README.md` ở gốc repository và `backend/README.md` là điểm bắt đầu chạy ứng dụng. Bản báo cáo V1 được giữ local và không đưa lên Git.
