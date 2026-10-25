# Mã tham chiếu trước tích hợp

Các file trong `pre-integration/` là triển khai/schema/test trước khi thống nhất module. Không biên dịch hoặc chạy migration từ thư mục này. Chức năng đang chạy nằm trong `backend/src/` và được mô tả tại [MERGE_NOTES.md](../../MERGE_NOTES.md).

Lưu lại để nhóm đối chiếu khi cần; không xóa lịch sử hay mất commit gốc của thành viên. Một số lớp trùng và schema H2/SQL Server không thể cùng chạy với schema MariaDB chung. Test của các triển khai bị thay thế đi cùng bản tham chiếu; bộ test hiện hành kiểm tra các adapter đã tích hợp.
