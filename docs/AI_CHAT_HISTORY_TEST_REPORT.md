# Kết quả kiểm tra lịch sử chatbot — 27/11/2026

Kiểm tra trên nhánh `Duc`, Windows, Java 21, MariaDB 12.2.2, MongoDB 6.0.8, backend 8080 và Vite 5180. MariaDB và MongoDB chạy thật trên máy. Các file Word và sơ đồ đang sửa được giữ riêng, không thuộc thay đổi này.

## Kiểm tra tự động

| Lượt chạy | Kết quả thực tế |
| --- | --- |
| Backend `mvnw.cmd -q verify` | Thành công; 281 test đã chạy, 163 test được bỏ qua theo điều kiện môi trường; 0 failure/error |
| `AssistantHistoryIntegrationTest` với hai database riêng | 7/7 đạt, dùng MariaDB và MongoDB thật |
| `OrderWorkflowIntegrationTest` với MariaDB riêng | 31/31 đạt, gồm xác nhận lặp, tranh chấp đồng thời và rollback |
| Frontend build và lint | Thành công |
| Frontend `npm run test:assistant` | 8/8 đạt |
| Import schema + seed vào MariaDB trống riêng | Thành công: 38 bảng trong schema, 232 sản phẩm |
| Chạy script chuẩn bị MongoDB index | Thành công, không tạo TTL |
| Đối chiếu backup trước migration | Cả 13 tin còn tồn tại của 3 tài khoản cũ đã có trong MongoDB; 232 sản phẩm, 2.801 biến thể và toàn bộ tồn kho giữ nguyên |

38 test tích hợp là một lượt chạy riêng; không cộng các test skipped thành test đạt. Các integration test dùng dữ liệu kiểm thử và không xác nhận chất lượng trả lời của model thật. Các dịch vụ SMTP/Google OAuth/thanh toán QR không nằm trong phạm vi kiểm tra này.

Các ca lịch sử kiểm tra: giữ 70 tin dù bộ nhớ làm việc chỉ còn 20; phân trang không trùng/mất tin; chuyển phiên và chống revision cũ; từ chối tài khoản khác; xuất lại sau mất acknowledgement không nhân đôi; lỗi MongoDB được tiêm có kiểm soát rồi phục hồi đủ 30 tin; rollback MariaDB không xuất tin chưa commit; xóa không bị sự kiện cũ làm sống lại; 8 yêu cầu mở lần đầu đồng thời chỉ tạo một phiên.

Lệnh chạy integration, từ `backend/`, trên database **kiểm thử riêng** đã chuẩn bị bằng schema/seed:

```powershell
# Đặt SOLEVA_TEST_PASSWORD trong môi trường local, không ghi vào Git.
.\mvnw.cmd -q test '-Dtest=AssistantHistoryIntegrationTest,OrderWorkflowIntegrationTest' `
  '-Dsoleva.history.test=true' `
  '-Dsoleva.test.url=jdbc:mariadb://127.0.0.1:3306/soleva_history_test_20261127' `
  '-Dsoleva.test.mongo.uri=mongodb://127.0.0.1:27017/soleva_history_test_20261127'
```

Các integration test chủ động thay đổi dữ liệu; tuyệt đối không trỏ vào database cửa hàng đang dùng. Test lịch sử kiểm tra tiền tố database trước khi dọn fixture.

## Kiểm tra trên Chrome thật

- Gửi 12 lượt bằng UI → có 24 tin. Đây là câu gợi ý thiếu nhu cầu và tài khoản chưa có tracking nên dùng nhánh hỏi bổ sung của backend, không gọi model ở các lượt này.
- F5 → nhận 20 tin mới nhất; bấm tải tin cũ → thấy lại tin đầu. Tạo phiên mới, nhận lời chào từ model thật, chuyển về phiên đầu → vẫn giữ 24 tin.
- Tìm giày nam đen size 40 dưới 1 triệu bằng chat thật, chọn sản phẩm có trong response server và điền form nhận hàng. Báo giá trả `PREPARED`, chưa có orderId.
- Khởi động backend với URL MongoDB trỏ vào cổng không có server, không dừng dịch vụ MongoDB chung. Đăng nhập lại, UI báo kho lịch sử mất kết nối. Bấm xác nhận → tạo một đơn MariaDB thật; tồn biến thể giảm từ 5 xuống 4; có một sự kiện lịch sử chờ xuất.
- Khởi động lại backend với MongoDB thật → hàng đợi về 0; tin xác nhận được lưu vào MongoDB; mở UI vẫn thấy đúng mã đơn đã tạo.
- Hủy chính đơn thử qua UI → tồn về 5. Đơn hủy vẫn được giữ để đối chiếu; không xóa chứng cứ đơn hàng.
- Xóa một phiên thử bằng hai bước trên UI → phiên biến mất, chuyển sang phiên mới. Đăng nhập tài khoản khác → không thấy phiên của tài khoản trước.
- Viewport 360×800 → chat nằm trong màn hình, tải và cuộn tới tin đầu được; không có lỗi JavaScript được ghi nhận.
- Một fixture database riêng trong tài khoản thử kiểm tra trường hợp tin chứa lựa chọn mua đã nằm ngoài 20 tin mới nhất: F5/chuyển phiên vẫn hiện form; tải trang cũ chứa lựa chọn gốc không tạo hai form. Fixture đã được xóa qua UI sau kiểm tra. Đây là kiểm tra biên bằng fixture, không phải nội dung do model thật sinh ra.

Chứng cứ trên máy: `D:\www\soleva-backups\mongo-history-20261127\`, gồm báo cáo JSON, XML Surefire, ảnh `ui-01` đến `ui-07`, backup trước migration và log kiểm tra. Thư mục này có cả bản backup cấu hình riêng tư; không đưa cả thư mục lên Git.

Giới hạn: lịch sử đã bị phiên bản cũ cắt mất trước V11 không thể phục hồi nếu không có backup. Kiểm tra này xác nhận luồng local một backend; chưa phải kiểm thử tải hoặc triển khai nhiều instance.
