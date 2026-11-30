# Thiết lập thanh toán COD và QR

## Chuẩn bị

Database mới chạy lần lượt [01_soleva_schema.sql](../../backend/database/01_soleva_schema.sql) và [02_soleva_data.sql](../../backend/database/02_soleva_data.sql). Không nhập lại file schema vào database đã có dữ liệu. Reload Maven để dùng MariaDB JDBC 3.5.10 và khởi động lại backend với cấu hình UTC mới. Chạy frontend bằng `npm run dev` trong `frontend/`.

Giữ JDBC URL/mật khẩu cá nhân hiện có. Proxy Vite giữ Host để thao tác ghi từ SPA không bị chặn nhầm CORS.

## COD

Khách chọn thanh toán khi nhận hàng. Admin vào Đơn hàng → Chi tiết:

1. Xác nhận đơn và chuyển đang giao.
2. Sau đối soát tiền thu hộ, nhập số tiền thực nhận và mã biên lai, bấm xác nhận thu tiền.
3. Chuyển hoàn thành; backend chặn khi tiền chưa được xác nhận.

## QR

Đặt các biến môi trường trong cửa sổ chạy backend hoặc IntelliJ Run Configuration:

| Biến | Nội dung |
|---|---|
| VIETQR_BANK_BIN | BIN 6 chữ số của ngân hàng nhận (mặc định `970422`) |
| VIETQR_BANK_NAME | Tên ngân hàng (mặc định `MB Bank`) |
| VIETQR_ACCOUNT_NUMBER | Số tài khoản nhận tiền |
| VIETQR_ACCOUNT_HOLDER | Tên chủ tài khoản |
| VIETQR_EXPIRE_MINUTES | Thời hạn mã QR theo phút (mặc định `15`; quá hạn hệ thống tự hủy đơn chưa thanh toán) |

Nếu chưa cấu hình hợp lệ thì checkout chỉ hiện COD và API QR trả `QR_NOT_CONFIGURED`. Khi hết hạn QR, job định kỳ (`soleva.orders.expiry-delay-ms`, mặc định `3000` ms) tự động đánh dấu thanh toán không thành công (`CANCELLED`), hủy đơn hàng và hoàn tồn kho.

Sau đặt đơn, khách xem QR/số tiền/tài khoản/nội dung/hạn trong trang thành công hoặc chi tiết đơn. Khi Admin sửa số lượng đơn chưa trả tiền, lấy lại mã theo revision hiện tại.

Ảnh lấy từ VietQR; thông tin tài khoản và nội dung vẫn hiện nếu ảnh không tải được. QR chỉ hướng dẫn chuyển khoản, không tự xác nhận tiền.

Admin đối chiếu tiền thực nhận, nhập đúng số tiền và mã giao dịch rồi xác nhận. Backend kiểm tra tiền/reference/version, khóa dữ liệu và chống dùng lại chứng từ; khách không có quyền ghi nhận thu tiền.

## Hủy, tiền đến muộn và hoàn

- Hủy khi chưa nhận tiền: trả tồn và hủy thanh toán.
- Hủy khi đã nhận tiền theo điều kiện nghiệp vụ: tạo refund PENDING. Admin hoàn bên ngoài hệ thống rồi nhập chứng từ để xác nhận.
- Tổng hoàn đã xong và đang chờ không vượt tiền nhận.
- QR nhận sau khi đơn đã hủy: dùng “Ghi nhận tiền đến sau khi hủy đơn”, tạo khoản chờ hoàn. Đơn vẫn CANCELLED, không trừ tồn lại.
- Retry cùng chứng từ không thu/hoàn hai lần; dữ liệu đổi thì tải lại chi tiết để lấy version.

Các nút này ghi nhận khoản đã thực sự nhận/hoàn, không phải lệnh chuyển tiền ngân hàng. Nếu muốn bật đối soát QR tự động qua BankHook, cấu hình các thuộc tính `soleva.payment.vietqr.*` và `soleva.payment.bankhook.*` trong `application-local.properties` (xem `application-local.properties.example`) để dùng chế độ Pull (`sync-enabled=true`) hoặc Push Webhook có ký HMAC (`POST /api/v1/webhooks/bankhook`). Không cấu hình tên miền nội bộ hay URL cố định chứa thông tin riêng vào source công khai.

## Kiểm tra demo

Thử COD đến COMPLETED; QR với cùng hạn giữa thông tin đơn/thanh toán; hủy đã trả tiền và xác nhận hoàn; nhập sai tiền/version hoặc dùng lại chứng từ; khách xem thanh toán người khác phải bị từ chối.

Đặt thành công dọn giỏ sau commit. Mất response có thể retry cùng request key kể cả sau reload tab. SMTP và OAuth cần cấu hình riêng theo SOCIAL_AND_OTP_SETUP.md.

Chỉ cung cấp soleva.test.url/CATEGORY_TEST_DB_URL cho database thử nghiệm riêng. Không dùng database có dữ liệu thật.
