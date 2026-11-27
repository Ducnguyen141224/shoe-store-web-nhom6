# Lịch sử chatbot SOLEVA: MariaDB và MongoDB

## Dữ liệu nằm ở đâu?

MariaDB tiếp tục lưu sản phẩm, biến thể, giá, tồn kho, đơn hàng, thanh toán, đánh giá, CMS, tracking và vector. MongoDB chỉ bổ sung kho lịch sử chatbot; không chuyển các nghiệp vụ bán hàng sang MongoDB.

| Kho | Nội dung | Mục đích |
| --- | --- | --- |
| MongoDB `chat_conversations` | ID cuộc trò chuyện, userId, tiêu đề, thời gian tạo/cập nhật, số tin | Liệt kê các cuộc trò chuyện riêng của tài khoản |
| MongoDB `chat_messages` | ID tin, userId, conversationId, vai trò, nội dung, kết quả sản phẩm/tool, thứ tự, thời gian | Giữ toàn bộ lịch sử và phân trang tin cũ |
| MariaDB `assistant_conversations` | Tối đa 20 tin gần nhất của từng cuộc trò chuyện, kết quả tìm gần nhất, lựa chọn mua, ID đơn nháp | Bộ nhớ làm việc và kiểm tra giao dịch bằng SQL |
| MariaDB `assistant_chat_accounts` | Cuộc trò chuyện đang mở, revision toàn tài khoản | Khôi phục phiên đang mở, chống ghi đè giữa các tab |
| MariaDB `assistant_history_outbox` | Sự kiện chưa xuất sang MongoDB, số lần thử, thời điểm thử lại | Không mất tin khi MongoDB tạm ngắt kết nối |
| MariaDB `assistant_order_drafts` | Báo giá, thông tin nhận hàng, trạng thái xác nhận và orderId | Giữ nguyên luồng xác nhận đơn trong transaction MariaDB |

Không có TTL cho hai collection lịch sử. Tin không tự bị xóa khi vượt 20 hoặc khi bấm **Cuộc trò chuyện mới**. Người dùng có thể xóa rõ ràng một cuộc trò chuyện bằng nút xóa và xác nhận; thao tác này không hủy đơn hàng. Hệ thống giữ dấu đã xóa tối thiểu, không giữ nội dung, để sự kiện cũ không làm sống lại lịch sử.

## Cài đặt trên máy thành viên

1. Cài/chạy MongoDB trên máy hoặc dùng một MongoDB server của nhóm. Không bắt buộc Docker. Máy triển khai đã kiểm tra trực tiếp với MongoDB 6.0.8; môi trường mới nên chọn phiên bản còn được nhà cung cấp hỗ trợ.
2. Máy mới: chạy hai file MariaDB `backend/database/01_soleva_schema.sql` và `02_soleva_data.sql` như hướng dẫn setup. Schema mới đã có các bảng lịch sử cần thiết.
3. Máy đã có schema đến V10, Flyway đang tắt: backup trước, chọn đúng database rồi chạy **một lần** `backend/src/main/resources/db/migration/V11__persistent_chat_history.sql`. Không import lại file schema/data. Nếu Flyway đang quản lý schema, để Flyway chạy V11 theo quy trình đang dùng; không sửa checksum các migration đã áp dụng.
4. Trong `application-local.properties`, thêm URL MongoDB (kích hoạt profile `local`), hoặc đặt biến môi trường `MONGODB_URI`:

```properties
spring.data.mongodb.uri=mongodb://127.0.0.1:27017/soleva_chat?serverSelectionTimeoutMS=3000&connectTimeoutMS=3000&socketTimeoutMS=10000
app.ai.history.enabled=true
app.ai.history.poll-ms=3000
```

Nếu có username/password, chỉ điền trong file local hoặc secret môi trường, không commit. `app.ai.history.enabled=false` chỉ dừng worker nền, không chuyển lịch sử trở về chế độ cũ. Giữ worker bật khi vận hành.

5. Backend tự tạo collection/index khi truy cập lịch sử lần đầu. Có thể chuẩn bị bằng `mongosh --file backend/database/03_soleva_chat_mongodb.js` từ gốc repository; script không xóa dữ liệu. URL của script phải cùng database với backend.
6. Khởi động lại backend, đăng nhập CUSTOMER hoặc ADMIN rồi mở Sole. Tài khoản STAFF không được dùng API assistant theo phân quyền hiện tại.

V11 xuất cửa sổ tin còn tồn tại trong MariaDB sang MongoDB bằng outbox. Các tin đã bị phiên bản cũ cắt bỏ trước migration không thể phục hồi từ database hiện tại; cần backup cũ nếu muốn khôi phục chúng.

## Luồng một lượt chat

1. Backend lấy userId từ phiên đăng nhập và tải cuộc trò chuyện đang chọn từ MariaDB.
2. Tạo ngữ cảnh từ tối đa 20 tin mới nhất. Mỗi tin được giới hạn 4.000 ký tự; tổng phần lịch sử giới hạn 16.000 byte UTF-8. Đây là giới hạn kích thước bảo thủ, **không phải bộ đếm token chính xác**. System prompt, câu hiện tại và dữ liệu RAG được tạo riêng như trước.
3. Gọi model, tìm sản phẩm và kiểm tra giá/tồn qua luồng hiện có. Không gửi toàn bộ lịch sử MongoDB sang model.
4. Lưu bộ nhớ làm việc và sự kiện xuất lịch sử trong cùng transaction MariaDB. Kiểm tra revision để từ chối kết quả đã lỗi thời khi tab khác đổi phiên/reset.
5. Worker xuất sự kiện theo thứ tự sang MongoDB, dùng ID tin ổn định để không nhân đôi khi thử lại. Chỉ đánh dấu đã giao và xóa payload khỏi outbox sau khi MongoDB đã nhận thành công. Đọc lịch sử cũng thử đẩy các sự kiện đang chờ của tài khoản.
6. Nếu MongoDB lỗi, tin vẫn ở outbox. Chat tiếp tục dùng bộ nhớ MariaDB và giao diện báo kho lịch sử tạm mất kết nối. Khi phục hồi, worker thử lại và khôi phục lịch sử đầy đủ. Worker xử lý tối đa 100 sự kiện mỗi lượt; backlog lớn cần nhiều lượt.

Xác nhận đơn vẫn chỉ dùng transaction MariaDB. MongoDB không tham gia transaction trừ kho/tạo đơn, nên lỗi kho lịch sử không biến một đơn đã tạo thành thất bại. Phải bấm xác nhận trên form; model không có quyền tự tạo đơn cuối cùng.

## API và giao diện

| API | Công dụng |
| --- | --- |
| `GET /api/v1/assistant/history/current` | Cuộc trò chuyện hiện tại và 20 tin mới nhất |
| `GET /api/v1/assistant/history/conversations` | Danh sách lịch sử của chính tài khoản |
| `POST /api/v1/assistant/history/conversations` | Tạo cuộc trò chuyện mới, giữ phiên cũ |
| `POST /api/v1/assistant/history/conversations/{id}/activate` | Chuyển sang cuộc trò chuyện cũ |
| `GET /api/v1/assistant/history/conversations/{id}/messages?before=...` | Tải tối đa 20 tin cũ hơn bằng cursor |
| `DELETE /api/v1/assistant/history/conversations/{id}` | Xóa lịch sử sau khi người dùng xác nhận |

API luôn kiểm tra quyền sở hữu. Không nhận userId từ model/client. API ghi yêu cầu CSRF. Trên UI: chọn cuộc trò chuyện trong danh sách, bấm **Tải tin nhắn cũ hơn** để xem tiếp, hoặc **Cuộc trò chuyện mới** để bắt đầu phiên khác. Chọn lại phiên cũ khôi phục kết quả tìm và lựa chọn mua; báo giá vẫn phải hợp lệ theo kiểm tra hiện có. Xóa phiên đang mở tự chuyển sang phiên mới.

## Tự kiểm tra

- Gửi trên 10 lượt hỏi/đáp, F5: tải 20 tin mới nhất, bấm tải cũ để thấy các tin đầu.
- Tạo phiên mới, quay lại phiên cũ: lịch sử và kết quả tìm vẫn còn.
- Đăng nhập tài khoản khác: không thấy và không mở được phiên của tài khoản trước.
- Mở hai tab, đổi phiên ở tab thứ hai rồi gửi ở tab cũ: server từ chối revision cũ; tải lại trước khi gửi tiếp.
- MongoDB tạm không kết nối: giao diện báo rõ, outbox tăng; phục hồi kết nối: số tin xuất đủ, không nhân đôi.
- Đặt hàng qua chat: xem báo giá chưa tạo đơn; xác nhận tạo đúng một đơn MariaDB. Thử lại cùng bản nháp không tạo thêm đơn.

Backup cả MariaDB lẫn MongoDB trước khi đổi schema hoặc chuyển máy. “Lưu lâu dài” nghĩa là không tự cắt/xóa theo số tin hoặc thời hạn; vẫn cần backup để phòng mất ổ đĩa.

Tham khảo cấu hình: [Spring Boot 3.5 MongoDB](https://docs.spring.io/spring-boot/3.5/reference/data/nosql.html), [MongoDB indexes](https://www.mongodb.com/docs/manual/indexes/).
