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
- [Lịch sử chatbot MongoDB theo cuộc trò chuyện](AI_CHAT_HISTORY.md).
- [Kết quả kiểm tra lịch sử chatbot](AI_CHAT_HISTORY_TEST_REPORT.md).
- [API tài khoản](backend/ACCOUNT_API.md).
- [Cấu hình email, OTP và Google](backend/SOCIAL_AND_OTP_SETUP.md).
- [Cấu hình thanh toán](backend/PAYMENT_SETUP.md).
- [Chạy backend trong IntelliJ](backend/RUN_IN_INTELLIJ.md).
- [Tìm giày bằng ảnh](backend/ASSISTANT_IMAGE_SEARCH.md).

## Sản phẩm và giao diện

- [Mô tả sản phẩm](PRODUCT.md), [thiết kế chung](DESIGN.md).
- Giao diện: [thiết kế](frontend/DESIGN.md), [mô tả](frontend/PRODUCT.md), [trang chủ](frontend/HOME_REDESIGN.md).

## Database

Toàn bộ SQL thủ công cho MariaDB được gom gọn thành đúng 2 file trong `backend/database/`:

- [Tạo database và 40 bảng (DDL)](../backend/database/01_soleva_schema.sql): chạy trước trên database trống, đã hợp nhất đến V11.
- [Toàn bộ dữ liệu cửa hàng & 200 mẫu Biti's (DML)](../backend/database/02_soleva_data.sql): chạy sau `01_soleva_schema.sql` (an toàn khi chạy lặp lại; gồm 32 mẫu nền + 200 mẫu Biti's + tồn kho demo).
- [Hướng dẫn tải 393 ảnh thật cho bộ 200 mẫu Biti's](../output/catalog-200/README.txt).
- [Chuẩn bị index lịch sử MongoDB](../backend/database/03_soleva_chat_mongodb.js): bổ sung cho kho lịch sử chat, không thay thế hai file SQL MariaDB.

`README.md` ở gốc repository và `backend/README.md` là điểm bắt đầu chạy ứng dụng. Bản báo cáo V1 được giữ local và không đưa lên Git.
