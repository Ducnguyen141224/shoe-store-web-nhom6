# Spring AI Vector Database và User Tracking trong SOLEVA

## Hai kết nối AI độc lập

- Chat: Spring AI → 9Router tại `AI_BASE_URL` → model `AI_MODEL` (hiện là `soleva-combo`).
- Embedding: Spring AI → **Google Gemini API trực tiếp**, sử dụng `GEMINI_API_KEY`.
- MariaDB Vector lưu vector; MariaDB vẫn là nguồn dữ liệu nghiệp vụ.

Phần embedding tái sử dụng `OpenAiEmbeddingModel` của Spring AI vì Google có endpoint tương thích giao thức OpenAI. Request thực sự gửi đến `https://generativelanguage.googleapis.com/v1beta/openai/embeddings`, không gửi đến OpenAI hoặc 9Router. Không cần Ollama. Tài liệu Google: https://ai.google.dev/gemini-api/docs/openai#embeddings

## Cấu hình chạy

### Dùng file local trong IntelliJ

File `backend/src/main/resources/application-local.properties` được Git bỏ qua. Điền key 9Router vào `spring.ai.openai.api-key` và key Gemini vào `app.ai.embedding.api-key`, rồi đặt **Active profiles = local** trong cấu hình chạy `SolevaApplication`. Hai ô key được để trống để bạn tự điền trên máy. Khởi động lại backend sau khi sửa.

Profile local đã có sẵn URL 9Router, model `soleva-combo`, model embedding Gemini và bảng vector MariaDB; không cần các biến môi trường AI khi dùng profile này. Nếu đã đặt các biến môi trường trực tiếp dạng `SPRING_AI_OPENAI_*` hoặc `APP_AI_*`, chúng có độ ưu tiên cao hơn file nên cần kiểm tra/xóa cấu hình cũ tương ứng. Các biến `AI_BASE_URL`, `AI_MODEL`, `AI_API_KEY`, `GEMINI_API_KEY`, `AI_RAG_ENABLED` được tham chiếu trong cấu hình chung không còn cần cho các giá trị đã ghi trực tiếp trong file local.

Chỉ chia sẻ `application-local.properties.example` làm mẫu; không điền key thật vào file mẫu. File local nằm trong resources nên có thể được đưa vào bản build trên máy; không chia sẻ JAR/target chứa key thật. Khi không dùng profile local, dùng cách biến môi trường bên dưới.

### Dùng biến môi trường

Trong IntelliJ → Run → Edit Configurations → Environment variables, giữ các biến chat và bổ sung:

```text
GEMINI_API_KEY=<key Gemini của bạn>
AI_RAG_ENABLED=true
```

Các giá trị mặc định:

```text
GEMINI_EMBEDDING_MODEL=gemini-embedding-001
AI_VECTOR_TABLE=soleva_vectors_gemini_001_v1
AI_VECTOR_DIMENSIONS=3072
```

MariaDB Vector dùng chung `spring.datasource` với database nghiệp vụ. Cần MariaDB 11.7 trở lên; máy hiện đã cài MariaDB 12.2. Không cần Qdrant, Ollama hoặc Docker. Spring AI tự tạo bảng vector riêng khi bật RAG (`initializeSchema=true`); tài khoản DB cần quyền CREATE TABLE/INDEX cùng quyền đọc ghi bảng đó. Không tự xóa bảng vector cũ (`removeExistingVectorStoreTable=false`).

Không ghi key vào source hoặc frontend. Khi chưa có key, giữ `AI_RAG_ENABLED=false`; chat vẫn chạy và trả trạng thái chưa bật catalog.

Khi bật RAG, `AssistantRagConfig` tạo `MariaDBVectorStore` với COSINE distance mặc định. Bảng có id tài liệu, nội dung, metadata JSON và cột VECTOR(3072) có vector index. Giá và kho vẫn đọc từ các bảng sản phẩm hiện có, không lấy từ nội dung vector.

Tài liệu Spring AI 1.1.8: https://docs.spring.io/spring-ai/reference/1.1/api/vectordbs/mariadb.html

## Bảng tracking

Migration mới: `backend/src/main/resources/db/migration/V6__user_interaction_events.sql`.

Nếu Flyway đang quản lý đầy đủ schema, chạy migration theo quy trình hiện có. Nếu dùng database đã import bằng SQL và `FLYWAY_ENABLED=false`, chạy riêng nội dung file V6 trên đúng database SOLEVA. Không bật Flyway tùy tiện trên schema cũ chưa baseline và không import lại V1.

V6 chỉ bổ sung bảng `user_interaction_events`; không thay thế bảng sản phẩm hoặc tài khoản. Bảng tracking lưu UUID sự kiện, user ID lấy từ phiên đăng nhập, loại tương tác, product ID và thời gian server UTC. Riêng bảng tracking không lưu nội dung hội thoại, email, IP hay thao tác gõ phím. Bộ nhớ chat riêng ở V7 có lưu nội dung hội thoại theo tài khoản.

## Đồng bộ catalog

Catalog đồng bộ tự động khi bật RAG. Nếu dựng database mới từ đầu, chạy `backend/database/01_soleva_schema.sql` (đã gồm đầy đủ V6–V8). Nếu nâng cấp database cũ khi Flyway tắt, áp dụng thêm migration `V8__assistant_catalog_sync_jobs.sql` trước khi chạy backend mới. Không import lại schema vào database đang có dữ liệu.

Luồng tự động:

1. Tạo/sửa/publish/ngừng bán/xóa sản phẩm ghi tác vụ vào `assistant_catalog_sync_jobs` trong cùng transaction với thay đổi catalog. Đổi tên hoặc ẩn/hiện danh mục cũng xếp hàng các sản phẩm liên quan. Thay đổi chỉ về giá, giá so sánh, slug hoặc tồn kho không tạo lại embedding.
2. Worker riêng chỉ nhìn thấy tác vụ đã commit, kiểm tra mỗi 5 giây, tối đa 8 tác vụ mỗi lượt. Không dùng chung luồng scheduler email/đơn hàng và không gọi Gemini trong transaction lưu sản phẩm.
3. Đọc lại sản phẩm hiện tại. Sản phẩm ACTIVE với danh mục active được ghép tên, danh mục, giới tính, chất liệu, mô tả; Gemini tạo embedding rồi upsert bằng UUID ổn định và metadata productId. Sản phẩm nháp/ẩn/đã xóa được xóa vector bằng chính UUID đó, không gọi embedding.
4. Hash nội dung kèm model/số chiều/tên bảng giúp bỏ qua embedding khi không thay đổi. Khi khởi động và mỗi 10 phút, đối chiếu lại catalog để bắt các thay đổi import/chỉnh SQL trực tiếp. Lượt đối chiếu này không bỏ qua thời gian chờ của tác vụ đang lỗi.
5. Gemini lỗi: giữ tác vụ và thử lại với thời gian chờ tăng dần 15 giây đến tối đa 15 phút. Chỉ lưu tên lớp lỗi, không lưu key hoặc nội dung lỗi từ nhà cung cấp. Thay đổi sản phẩm đã commit vẫn thành công.
6. Một dòng queue cho mỗi product ID, có revision và lease 10 phút. Nếu sản phẩm đổi trong lúc embedding, hoàn tất tác vụ cũ không xóa mất tác vụ mới. Backend dừng giữa chừng thì lần chạy sau nhận lại lease hết hạn. Thiết kế hiện phù hợp một instance backend; có độ trễ đồng bộ, SQL nghiệp vụ vẫn kiểm tra sản phẩm/giá/tồn khi trả kết quả và tạo đơn.

Nút **Đồng bộ catalog AI** vẫn dùng để buộc tạo lại embedding toàn bộ (lần đầu/khắc phục index thiếu). `POST /api/v1/admin/assistant/index` yêu cầu ADMIN + CSRF, trả `status=QUEUED` và `queuedProducts`; chưa phải đã đồng bộ xong. Worker xử lý cùng hàng đợi, dashboard tự đọc số chưa hoàn tất/đang xử lý/chờ thử lại mỗi 15 giây. Vector mồ côi của sản phẩm đã xóa trước khi cài cơ chế queue này chưa được phát hiện chỉ từ bảng sản phẩm; SQL vẫn loại khi tìm kiếm, có thể cần tái tạo bảng vector khi dọn index cũ.

Mặc định `AI_CATALOG_SYNC_ENABLED=true`, `AI_CATALOG_SYNC_POLL_MS=5000`. Tắt cờ sẽ dừng worker và nút xếp hàng toàn bộ; thay đổi catalog vẫn giữ tác vụ để xử lý khi bật lại. Khi RAG tắt, không gọi Gemini. Không cần thêm API key ngoài cấu hình Gemini embedding hiện có.

Khi đổi model embedding hoặc số chiều, tạo bảng vector mới và đồng bộ lại toàn bộ; không trộn vector từ các model khác nhau dù cùng số chiều. Bảng vector mặc định mới tách biệt với thử nghiệm bge-m3 cũ.

## Luồng chatbot RAG

```text
Khách hỏi trong chatbot Sole
  → phân biệt lượt trò chuyện và yêu cầu sản phẩm
  → chào/cảm ơn/giải thích: không cấp tool catalog, không đọc profile hành vi
  → gợi ý cá nhân chung chung, chưa có nhu cầu rõ trong tin nhắn/lịch sử: server kiểm tra tracking
  → chưa có tracking hoặc tracking lỗi: lưu câu hỏi bổ sung nhu cầu, không gọi model/vector
  → có tracking: server tìm với danh mục quan tâm trước, model diễn đạt từ kết quả đã kiểm tra
  → lượt tư vấn khác: cung cấp tool và ngữ cảnh quan tâm của tài khoản
  → model gọi searchProducts khi cần tìm sản phẩm thật, dùng lịch sử để hiểu câu tiếp nối
  → Gemini tạo vector truy vấn
  → MariaDB Vector tìm tối đa 30 sản phẩm tương đồng
  → MariaDB nghiệp vụ kiểm tra giá và biến thể còn hàng
  → model diễn đạt kết quả, server loại dấu sao Markdown
  → frontend hiện lời trả lời và thẻ sản phẩm nếu tool thực sự tìm được kết quả
```

`AssistantCatalogReader` chỉ giữ transaction trong lúc đọc SQL, không giữ transaction khi gọi AI. Giá và tồn kho không lấy từ vector cũ. Chỉ hiển thị biến thể active, có màu/size active, đã khởi tạo kho và số lượng lớn hơn 0.

Trạng thái retrieval: MATCHED là có sản phẩm; NO_MATCH là chưa tìm được trong lần tra cứu; DISABLED là chưa bật RAG; UNAVAILABLE là embedding/vector bị lỗi. Không xem lỗi kết nối là cửa hàng hết hàng.

Bộ lọc hiện là parser cho các mẫu phổ biến như “dưới 1 triệu”, “dưới 900k”, “size 42”, “màu đen”, “nam/nữ”. Đây chưa phải bộ hiểu mọi điều kiện ngôn ngữ; chưa hỗ trợ đầy đủ khoảng giá, phủ định, nhiều màu hoặc mọi cách đổi yêu cầu. Semantic retrieval có thể bỏ sót sản phẩm ngoài top 30. Không tuyên bố kết quả đầy đủ tuyệt đối.

## Tracking trên UI

Ba sự kiện hiện được ghi nhận cho tài khoản đã đăng nhập:

| Sự kiện | Nơi phát sinh | Ý nghĩa |
|---|---|---|
| PRODUCT_VIEW | ProductDetailPage | Đã tải được trang sản phẩm |
| CART_ADD | CartProvider sau khi thêm thành công | Thêm sản phẩm vào giỏ thành công |
| AI_RECOMMENDATION_CLICK | Thẻ sản phẩm trong chatbot | Người dùng nhấn gợi ý AI |

Frontend gọi `POST /api/v1/interactions` bằng HTTP helper có sẵn để gửi cookie và CSRF. Server lấy user ID từ phiên đăng nhập, không tin user ID từ payload. UUID giúp bỏ sự kiện trùng; frontend chống lặp view trong 30 giây và sự kiện khác trong 1 giây. Lỗi tracking không làm thất bại mua hàng hoặc điều hướng.

Admin đọc `GET /api/v1/admin/assistant/tracking?days=30`, xem tổng từng loại và các sản phẩm có nhiều tương tác. Đây là số lượt sự kiện, không phải số khách duy nhất, tỷ lệ chuyển đổi hay chứng cứ đơn hàng. Tracking vừa phục vụ phân tích, vừa tạo ngữ cảnh quan tâm riêng theo tài khoản cho trợ lý. Chỉ đọc dữ liệu của user ID lấy từ phiên đăng nhập.

## Kịch bản thuyết trình

1. Giải thích embedding biến nội dung thành vector và MariaDB Vector tìm nội dung gần nghĩa.
2. Mở dashboard admin, quan sát đồng bộ tự động và đợi số chưa hoàn tất về 0. Nút đồng bộ toàn bộ là tùy chọn để buộc tái tạo.
3. Đăng nhập khách hàng, hỏi “giày nhẹ thoáng đi học dưới 1 triệu size 42”.
4. Giải thích vector tìm theo nghĩa, SQL kiểm tra điều kiện chính xác và model chat diễn đạt kết quả.
5. Nhấn sản phẩm gợi ý, chọn biến thể và thêm giỏ.
6. Quay lại dashboard, làm mới số liệu và giải thích ba sự kiện tracking.
7. Minh họa khi MariaDB Vector không hoạt động: hệ thống báo chưa tra cứu được, không tự tạo tồn kho.

## Kiểm tra và giới hạn vận hành

Các unit/MVC test kiểm tra parser, kiểm tra lại SQL, lỗi vector, quyền CUSTOMER/ADMIN, CSRF và chặn role system do client gửi. `GeminiEmbeddingConfigTest` dùng mock HTTP để kiểm tra đúng URL Google, model và key riêng; không tốn quota. `AssistantVectorLiveTest` chạy khi `MARIADB_VECTOR_LIVE_TEST=true`, kết nối MariaDB thật từ datasource và dùng vector kiểm soát để kiểm tra tạo bảng, upsert, cosine search và xóa. Test chỉ tạo/xóa bảng thử có tiền tố `soleva_vectors_test_`, không sửa bảng nghiệp vụ, không gọi Gemini.

Code mặc định chưa bật RAG. Cần key hợp lệ, hạn mức Gemini, MariaDB có vector và migration V8 để chạy tự động end-to-end. Cá nhân hóa hiện là tín hiệu ngữ cảnh và bổ sung danh mục vào truy vấn khi khách muốn gợi ý riêng, chưa phải mô hình recommender được huấn luyện hoặc xếp hạng học máy.

## User Understanding và Tool Calling

`AssistantUnderstandingService` tổng hợp tối đa 8 sản phẩm quan tâm trong 30 ngày của đúng tài khoản hiện tại. Trọng số đơn giản: xem sản phẩm 1 điểm, nhấn gợi ý AI 2 điểm, thêm giỏ 4 điểm. Chỉ dùng sản phẩm và danh mục đang hoạt động. Điểm là tín hiệu tương tác, không chứng minh khách thích hoặc đã mua. Chưa thu thập màu/size khách chọn trong tracking nên không suy đoán hai thông tin này.

Profile được gửi vào system context dưới dạng dữ liệu JSON. Với yêu cầu cá nhân chung chung như “Gợi ý đôi phù hợp với tôi”, khi chưa có nhu cầu cụ thể trong tin nhắn/lịch sử server và chưa có kết quả lựa chọn trước đó, backend quyết định nhánh xử lý: nếu chưa có tracking hoặc tracking lỗi thì trả và lưu câu hỏi về mục đích, ngân sách, màu và size mà không gọi model/vector; nếu có tracking thì server gọi tìm kiếm với danh mục quan tâm trước và không cấp thêm tool để model thay kết quả bằng truy vấn chung. Với yêu cầu cụ thể hoặc ngữ cảnh mua hàng đã có, luồng tool calling bình thường tiếp tục; yêu cầu mới nhất được ưu tiên. Chỉ lịch sử user do server lưu được tính là nhu cầu, không dùng câu hỏi của assistant hoặc history client để vượt bước hỏi thêm.

`AssistantTools` được tạo riêng cho từng request, đăng ký qua `ChatClient.tools(...)`:

- `searchProducts(query, personalized)`: AI gọi tìm kiếm catalog thật; tối đa 3 lần mỗi lượt. Dùng cùng vector retrieval và bộ lọc giá/size/màu hiện có.
- `prepareCartAddition(productId, color, size, quantity)`: chỉ chuẩn bị đề xuất thêm giỏ. Product ID phải nằm trong kết quả tìm hiện tại hoặc kết quả gần nhất được server lưu. Backend chọn variant ID từ dữ liệu thật, kiểm tra sản phẩm active, đúng màu/size, số lượng 1–10 và đủ tồn.
- `prepareOrder(productId, color, size, quantity)`: chuẩn bị lựa chọn đặt mua để hiển thị form nhận hàng trong chat. Không tạo đơn và không xác nhận thay khách.

Frontend vẫn có thẻ **Xác nhận thêm vào giỏ** dùng API giỏ hiện tại. Ngoài ra, thẻ **Chuẩn bị đơn hàng** cho xem báo giá và xác nhận đặt hàng ngay trong chat, tái sử dụng nghiệp vụ checkout hiện có. Không tạo đơn chỉ từ lời model.

Giới hạn: model chat đằng sau 9Router phải hỗ trợ tool calling và router phải chuyển tiếp tool call đúng. Cần thử model thật trước khi demo. Các điều kiện ý định và sở thích hiện dùng quy tắc đơn giản; không hiểu mọi cách diễn đạt. Nếu “đôi này” không rõ sản phẩm, AI được hướng dẫn hỏi lại, và khách luôn kiểm tra biến thể trên thẻ trước khi thêm.

Kịch bản demo bổ sung: đăng nhập khách A, xem sản phẩm và thêm giỏ → hỏi “gợi ý theo sở thích của tôi” → kiểm tra danh mục và sản phẩm AI gợi ý → nói “Thêm [tên sản phẩm] màu đen size 42 vào giỏ” → xác nhận thẻ → mở giỏ/checkout. Đổi sang khách B để kiểm tra profile không dùng lịch sử của A. Trường hợp thiếu size hoặc tồn không đủ phải hỏi thêm/báo lỗi thay vì chọn thay khách.

## Hiển thị câu trả lời theo lượt

Không tra vector mặc định ở mọi tin nhắn. Lời chào, cảm ơn và câu hỏi giải thích thông thường không nhận tool catalog và không đính kèm sản phẩm cũ. `NOT_SEARCHED` biểu thị chưa thực hiện tìm kiếm, khác với `NO_MATCH` và lỗi kết nối. Với lượt có thể cần catalog, model quyết định gọi tool; nếu không gọi thì không có thẻ sản phẩm. Bộ nhận diện dùng quy tắc tiếng Việt phổ biến, chưa phải phân loại hoàn hảo mọi cách diễn đạt. Hướng dẫn trả lời dùng văn bản thuần và bước xử lý server loại các dấu sao/in đậm Markdown trước khi trả frontend.

## Bộ nhớ server và đặt đơn trong chat (V7)

Chạy `backend/src/main/resources/db/migration/V7__assistant_memory_and_order_drafts.sql` trên database đang dùng nếu Flyway tắt. Nếu đã quản lý schema bằng Flyway, cho Flyway chạy V7 theo quy trình hiện tại. Không import lại schema/dữ liệu cửa hàng.

- Từ V11, mỗi tài khoản có nhiều cuộc trò chuyện. `assistant_conversations` giữ bộ nhớ làm việc tối đa 20 tin gần nhất mỗi phiên, kết quả tìm, lựa chọn mua và ID bản nháp. MongoDB giữ toàn bộ lịch sử để F5/chuyển phiên/tải thêm tin cũ. Đây là bộ nhớ do ứng dụng quản lý, không phải ChatMemory Advisor tự động của Spring AI. Xem [cài đặt và luồng lịch sử](AI_CHAT_HISTORY.md).
- `assistant_order_drafts`: báo giá, biến thể, thông tin nhận hàng, mã bản nháp và đơn đã tạo. Dữ liệu nhận hàng nhập trong form riêng, không đưa vào prompt/model. Nếu người dùng tự gõ thông tin riêng trong tin nhắn, nó vẫn thuộc nội dung chat gửi cho model.
- `revision` chống ghi đè giữa các tab. Gọi AI bên ngoài transaction; chỉ lưu kết quả nếu revision không đổi. Client history cũ được bỏ qua, không dùng làm nguồn xác nhận giao dịch.
- "Đôi đầu tiên/thứ hai/thứ ba/thứ tư" dùng danh sách có thứ tự do server lưu; tool không được chuẩn bị một sản phẩm khác với thứ tự khách đã chỉ rõ. Biến thể luôn kiểm tra lại SQL.

Luồng đặt hàng:

1. Tìm sản phẩm → khách nói “Lấy đôi đầu tiên màu đen size 42, một đôi”.
2. Model gọi `prepareOrder` → server lưu lựa chọn, giao diện hiện form nhận hàng.
3. Điền form, bấm **Xem báo giá đơn hàng** → `POST /api/v1/assistant/orders/draft`. Backend tính tiền/phí ship/mã giảm giá bằng `CheckoutPricingService`; chưa giữ/trừ kho và chưa tạo đơn.
4. Kiểm tra sản phẩm, địa chỉ và tổng tiền → bấm **Xác nhận đặt hàng** → `POST /api/v1/assistant/orders/{id}/confirm` với `confirmed=true`, có phiên đăng nhập và CSRF.
5. Backend kiểm tra chủ sở hữu, bản nháp mới nhất, hạn báo giá 10 phút; gọi `OrderWorkflowService.create` để kiểm tra giá/tồn trong transaction, tạo đơn COD, trừ kho, tạo payment chưa thanh toán và outbox theo luồng hiện có.
6. ID bản nháp là idempotency key ổn định: bấm lại/gửi lại sau mất mạng trả cùng đơn. Hoàn tất bản nháp và tạo đơn nằm trong cùng transaction. Model không có tool `confirm`/`placeOrder` để tự vượt bước xác nhận.

Chat chỉ đặt một biến thể mỗi bản nháp, hỗ trợ COD; nhiều mặt hàng hoặc phương thức khác dùng checkout. Giỏ hiện tại không bị sửa/xóa bởi đặt hàng trong chat. Khi muốn mua thêm cùng sản phẩm, yêu cầu lựa chọn mới trong chat. Bản nháp cũ đã được thay thế hoặc báo giá đổi phải chuẩn bị lại. **Cuộc trò chuyện mới** bắt đầu phiên khác và giữ phiên cũ; lựa chọn/đơn nháp cũ chỉ dùng khi quay lại đúng phiên và còn hợp lệ. Không hủy đơn đã tạo.

UI đọc lịch sử qua `/api/v1/assistant/history/*`; `GET /api/v1/assistant/orders/draft` tải báo giá của phiên hiện tại. API cũ `GET /api/v1/assistant/conversation` vẫn trả bộ nhớ giới hạn; `DELETE /api/v1/assistant/conversation` tạo phiên mới, không xóa lịch sử cũ. Xóa lịch sử thật dùng DELETE theo ID phiên trong API history. Tất cả API assistant chỉ cho CUSTOMER/ADMIN; user ID luôn lấy từ Authentication, không nhận từ tool/model hoặc JSON client.
