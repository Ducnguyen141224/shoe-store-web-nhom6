# Thiết lập thanh toán COD và QR

## Chuẩn bị

Database mới chạy lần lượt [01_soleva_schema.sql](../../backend/database/01_soleva_schema.sql) và [02_soleva_data.sql](../../backend/database/02_soleva_data.sql). Không nhập lại file schema vào database đã có dữ liệu. Reload Maven để dùng MariaDB JDBC 3.5.10 và khởi động lại backend với cấu hình UTC mới. Chạy frontend bằng `npm run dev` trong `frontend/`.

Giữ JDBC URL/mật khẩu cá nhân hiện có. Proxy Vite giữ Host để thao tác ghi từ SPA không bị chặn nhầm CORS.

## COD

Khách chọn thanh toán khi nhận hàng. Admin vào Hủy / Đổi / Trả → Đơn hàng → Mở xử lý:

1. Xác nhận đơn và chuyển đang giao.
2. Sau đối soát tiền thu hộ, bấm **Xác nhận đã nhận tiền** và đồng ý trong hộp hỏi lại mã đơn, số tiền. Không cần nhập số tiền hay mã biên lai.
3. Chuyển hoàn thành; backend chặn khi tiền chưa được xác nhận.

## QR

Đặt các biến môi trường trong cửa sổ chạy backend hoặc IntelliJ Run Configuration:

| Biến | Nội dung |
|---|---|
| VIETQR_BANK_BIN | BIN 6 chữ số của ngân hàng nhận |
| VIETQR_BANK_NAME | Tên ngân hàng |
| VIETQR_ACCOUNT_NUMBER | Số tài khoản nhận của nhóm/cửa hàng |
| VIETQR_ACCOUNT_HOLDER | Tên chủ tài khoản |

Không đưa tài khoản giả vào cấu hình chạy thật. Chưa cấu hình hợp lệ thì checkout chỉ hiện COD và API QR trả QR_NOT_CONFIGURED.

Sau đặt đơn, khách xem QR/số tiền/tài khoản/nội dung/hạn trong trang thành công hoặc chi tiết đơn. Khi Admin sửa số lượng đơn chưa trả tiền, lấy lại mã theo revision hiện tại.

Ảnh lấy từ VietQR; thông tin tài khoản và nội dung vẫn hiện nếu ảnh không tải được. QR chỉ hướng dẫn chuyển khoản, không tự xác nhận tiền.

Admin kiểm tra tài khoản ngân hàng rồi bấm **Xác nhận đã nhận tiền**. Backend lấy số tiền đã lưu, kiểm tra reference/version và lưu người, thời điểm xác nhận. Khóa xác nhận nội bộ được tạo ổn định theo thanh toán và revision để bấm lặp không ghi nhận thêm lần nữa; đây không phải mã giao dịch do ngân hàng cung cấp. Khách và STAFF không có quyền xác nhận thu tiền.

API xác nhận nhận tiền chỉ cần `version` và `expectedReference`. Các trường `amount` và `reference` cũ là tùy chọn; nếu gửi `amount` thì phải khớp số tiền đã lưu. Nhận tiền chỉ cập nhật trạng thái thanh toán, không tự chuyển đơn sang Hoàn thành.

## Hủy, tiền đến muộn và hoàn

- Hủy khi chưa nhận tiền: trả tồn và hủy thanh toán.
- Hủy khi đã nhận tiền theo điều kiện nghiệp vụ: tạo refund PENDING. Admin hoàn bên ngoài hệ thống rồi nhập chứng từ để xác nhận.
- Tổng hoàn đã xong và đang chờ không vượt tiền nhận.
- QR nhận sau khi đơn đã hủy: dùng “Ghi nhận tiền đến sau khi hủy đơn”, tạo khoản chờ hoàn. Đơn vẫn CANCELLED, không trừ tồn lại.
- Bấm xác nhận nhận tiền lại không thu hai lần; xác nhận hoàn tiền vẫn dùng chứng từ hoàn. Dữ liệu đổi thì tải lại chi tiết để lấy version.

Các nút này ghi nhận khoản đã thực sự nhận/hoàn, không phải lệnh chuyển tiền ngân hàng. Chưa có webhook tự đối soát hay lệnh hoàn tiền tự động.

## Kiểm tra demo

Thử COD đến COMPLETED; hủy hộp xác nhận không ghi nhận tiền; QR với cùng hạn giữa thông tin đơn/thanh toán; hủy đã trả tiền và xác nhận hoàn; version cũ phải bị chặn; bấm lại không ghi nhận trùng; khách xem thanh toán người khác phải bị từ chối.

Đặt thành công dọn giỏ sau commit. Mất response có thể retry cùng request key kể cả sau reload tab. SMTP và OAuth cần cấu hình riêng theo SOCIAL_AND_OTP_SETUP.md.

Chỉ cung cấp soleva.test.url/CATEGORY_TEST_DB_URL cho database thử nghiệm riêng. Không dùng database có dữ liệu thật.
