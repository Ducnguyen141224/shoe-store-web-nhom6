# Tìm giày bằng ảnh trong chatbox

Khách hàng hoặc quản trị viên đăng nhập, mở Sole, bấm nút ảnh cạnh ô tin nhắn,
chọn ảnh và bấm gửi. Có thể gửi ảnh riêng hoặc kèm yêu cầu như `size 42 dưới 1 triệu`.
Ảnh có bản xem trước và nút bỏ; khi gửi lỗi, ảnh và nội dung được giữ lại để thử lại.

## Cấu hình

- Giữ nguyên `AI_BASE_URL`, `AI_API_KEY`, `AI_MODEL` của hệ thống hiện có.
- Model dùng cho ảnh phải hỗ trợ đầu vào hình ảnh qua API chat tương thích OpenAI.
  Đặt `AI_VISION_MODEL` nếu muốn dùng model khác; mặc định dùng `AI_MODEL`.
- Bật `AI_RAG_ENABLED=true`, cấu hình `GEMINI_API_KEY` và đồng bộ catalog như luồng
  tìm bằng văn bản hiện có. Catalog vector cần MariaDB 11.7 trở lên.
- Không cần thêm bảng dữ liệu hoặc migration. Thông tin nhạy cảm chỉ nằm ở backend.

## API

`POST /api/v1/assistant/search/image`, `multipart/form-data`:

| Trường | Kiểu | Ý nghĩa |
| --- | --- | --- |
| `image` | File, bắt buộc | JPEG, PNG hoặc WebP, tối đa 8 MB và 25 triệu điểm ảnh |
| `message` | Chuỗi, tùy chọn | Yêu cầu bổ sung, tối đa 2.000 ký tự |
| `revision` | Số nguyên không âm, tùy chọn | Phiên bản hội thoại, cùng quy tắc với API chat |

Endpoint dùng session đăng nhập, quyền `CUSTOMER` hoặc `ADMIN` và CSRF như API chat.
Kết quả có cùng cấu trúc `AssistantChatResponse`, gồm câu trả lời, các sản phẩm,
trạng thái truy xuất và phiên bản hội thoại mới.

## Cách tìm và giới hạn

Backend giải mã ảnh thực tế trước khi gọi AI, không chỉ tin MIME do trình duyệt gửi.
AI mô tả loại giày, màu, kiểu dáng và chi tiết nhìn thấy, sau đó hệ thống tìm trong
catalog vector và kiểm tra lại giá, trạng thái bán, biến thể và tồn kho trong SQL.
Size, ngân sách và giới tính chỉ được lọc bắt buộc theo lời khách nhập, không theo
suy đoán từ ảnh. Kết quả là sản phẩm có đặc điểm tương tự, không xác nhận đúng mẫu
hay thương hiệu của ảnh gốc. Không nhận URL ảnh từ client để backend tải về.

Ảnh tìm kiếm chỉ được xử lý trong bộ nhớ và gửi tới nhà cung cấp AI đang cấu hình;
không ghi vào thư mục ảnh sản phẩm hay cơ sở dữ liệu. Hội thoại lưu mô tả ảnh và
danh sách sản phẩm để khách có thể hỏi tiếp `lấy đôi đầu tiên size 42`. Ảnh xem trước
chỉ tồn tại trong phiên giao diện hiện tại; tải lại trang sẽ thấy mô tả thay cho ảnh.
Một lượt tìm ảnh mới xóa lựa chọn mua/đơn nháp đang hoạt động để tránh đặt nhầm đôi cũ.

Ảnh không có giày hoặc quá mờ sẽ được yêu cầu chụp lại. Model không hỗ trợ ảnh,
lỗi AI, catalog chưa bật, lỗi truy xuất và không có kết quả được báo riêng.

## Kiểm tra

Trong `frontend/`: `npm run test:assistant`, `npm run typecheck`, `npm run lint`, `npm run build`.
Các test frontend kiểm tra multipart thực tế, dữ liệu file, CSRF, địa chỉ API cấu hình,
revision bằng 0, lỗi file và tin nhắn văn bản tiếp nối.

Trong `backend/`:

```powershell
.\mvnw.cmd "-Dtest=AssistantImageSearchServiceTest,AssistantImageAnalyzerTest,AssistantSecurityTest,AssistantRetrievalServiceTest,CatalogImageStorageTest,AssistantConversationTest" test
```

Các kiểm thử cô lập nhà cung cấp AI và catalog để kiểm tra dữ liệu ảnh gửi đi,
MIME, model được cấu hình, lỗi phân tích, lọc size/ngân sách, quyền truy cập/CSRF,
revision cũ, dữ liệu hội thoại, đơn nháp cũ và ảnh không hợp lệ. Khi chạy thật cần
thử thêm với ảnh giày và model đang cấu hình để đánh giá độ phù hợp của kết quả.
