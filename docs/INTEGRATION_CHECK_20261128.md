# Kiểm tra tích hợp các nhánh ngày 28/11/2026

Các nhánh có commit chưa nằm trong main: Duc, onhnam, Nguyên và thanhvu. Nhánh vannam không có commit mới. Tích hợp bằng merge commit, giữ commit gốc và cấu trúc backend/frontend/docs. Không đưa Word V2 đang sửa, sơ đồ local hoặc cấu hình bí mật vào các PR.

## Những điểm đã xử lý khi ghép nhánh

- Giữ bộ lọc AI mới khi tích hợp tìm bằng ảnh: chú thích chứa prompt injection bị chặn trước khi gọi bộ nhận diện.
- Chỉ nói khớp 100% khi dữ liệu ảnh trùng; kết quả so khớp hình ảnh theo ngưỡng được diễn đạt là tương đồng cao, chưa xác nhận đúng mẫu. Có test cho cả hai trường hợp.
- Giữ đồng thời giỏ tài khoản và luồng hậu mãi trong CheckoutController.
- Không sửa migration V10 nhân viên/đổi hàng và V11 lịch sử chat đã có trên main. Migration giỏ tài khoản chuyển thành V12; hậu mãi thành V13. Đã kiểm tra Flyway nâng cấp đến V13 trên database tách biệt.
- Cập nhật dọn fixture của bộ test đơn hàng theo thứ tự khóa ngoại của bảng hậu mãi, đổi hàng và giỏ tài khoản.
- Cập nhật test đổi hàng theo nghiệp vụ mới: từ chối đơn đã hoàn tiền toàn bộ; đơn đang hoàn một phần còn được xét theo số lượng chưa dùng cho đổi/trả. Không đổi code để làm mất chức năng hoàn từng phần.
- SQL bootstrap hợp nhất hiện có 41 bảng (kể cả bảng newsletter cũ để tương thích dữ liệu seed); tính năng nhận bản tin đã được gỡ khỏi API và UI.

## Kết quả chạy

| Kiểm tra | Kết quả |
| --- | --- |
| Backend Maven verify | Thành công; 494 test được phát hiện, 311 thực chạy và đạt, 183 skipped theo điều kiện môi trường |
| AccountCartIntegrationTest | 9/9 đạt trên MariaDB riêng; giỏ Guest, giỏ tài khoản, nhiều phiên, ghi đồng thời và checkout rollback |
| OrderWorkflowIntegrationTest | 31/31 đạt trên MariaDB riêng; giá/kho, đặt hàng và xác nhận lặp, thanh toán, rollback và Flyway |
| AfterSalesIntegrationTest | 16/16 đạt; hủy trước/sau duyệt, trả từng phần, quyền sở hữu, hoàn tiền và tranh chấp đổi/trả |
| StaffExchangeIntegrationTest | 13/13 đạt; CRUD nhân viên, thu hồi phiên, phân quyền và xử lý đổi hàng |
| AssistantHistoryIntegrationTest | 7/7 đạt trên MariaDB + MongoDB riêng; lịch sử hơn 20 tin, chuyển phiên, quyền sở hữu, retry và xóa |
| Frontend build/lint | Đạt |
| Test adapter frontend | 8 assistant + 3 staff đều đạt |
| Import schema + seed cho UI | Thành công, 41 bảng và dữ liệu catalog mẫu |

76 test tích hợp là các lượt chạy riêng với database riêng và có XML kết quả; không tính test skipped là đạt. Kết quả Maven verify là một lượt riêng, không phải tổng tất cả lượt kiểm tra.

## Chrome với backend và database thật

Ứng dụng kiểm thử chạy backend 8081, Vite 5181, database `soleva_merge_ui_test_281128abcd`; không dùng database cửa hàng đang làm việc. Không giả lập API.

1. Guest chọn size/màu sản phẩm thật và thêm vào giỏ qua UI.
2. Đăng nhập tài khoản có giỏ trống: nhận giỏ Guest.
3. Đăng nhập cùng tài khoản trong browser context khác: khôi phục giỏ đã lưu.
4. Gửi câu prompt injection trong chat: trả từ chối, không có thẻ sản phẩm.
5. Tải ảnh thật của shop rồi gửi qua input tìm ảnh: trả đúng productId 44. RAG được tắt trên server kiểm thử để xác nhận nhánh đối chiếu ảnh trực tiếp; bước này không gọi Vision AI hay embedding.
6. Khách tự hủy một đơn mẫu chưa duyệt qua form hậu mãi: yêu cầu hoàn tất.
7. Admin mở đủ 5 tab Đơn hàng, Yêu cầu hủy, Đổi hàng, Trả hàng và Hoàn tiền.
8. Admin tạo tài khoản nhân viên qua form.
9. Nhân viên đăng nhập được chuyển về khu vận hành; API quản lý nhân viên trả 403 cho tài khoản STAFF.

Không ghi nhận lỗi JavaScript hoặc phản hồi API lỗi ngoài dự kiến trong lượt UI cuối. HTTP 401 của `/auth/me` trước đăng nhập là kiểm tra phiên Guest bình thường; HTTP 403 kiểm tra quyền STAFF là kết quả mong đợi.

Giới hạn: chưa kiểm thử tải, gửi SMTP thật, Google OAuth thật, chuyển tiền QR hoặc model ngoài trong lượt tích hợp này. Không suy ra độ phủ mã nguồn từ tỷ lệ test chạy. Giữ các kết quả lịch sử trước đó trong báo cáo riêng theo ngày.

Chứng cứ local: `D:\www\soleva-backups\merge-20261128\` chứa log, XML test, báo cáo UI JSON và ảnh chụp. Có file cấu hình private phục vụ server kiểm thử trong thư mục này; không commit hoặc chia sẻ toàn bộ thư mục.

## Khi cập nhật máy đã có database

Máy đang dùng schema đến V11 và Flyway tắt cần backup rồi chạy V12__account_carts.sql và V13__after_sales_requests.sql một lần trên đúng schema trước khi chạy backend mới. Không nhập lại 01/02 vào database đang có dữ liệu. Nếu quản lý bằng Flyway, dùng quy trình migration/baseline đã thống nhất và không sửa checksum migration đã triển khai. Máy mới dùng hai file SQL hợp nhất rồi cấu hình MongoDB theo AI_CHAT_HISTORY.md.
