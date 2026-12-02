# Backend SOLEVA

Bản mới gồm catalog, giỏ Guest và giỏ tài khoản, checkout/đơn hàng, thanh toán/hoàn tiền, kho và chức năng mở rộng. Đọc [thiết lập COD/QR](../docs/backend/PAYMENT_SETUP.md) cùng hướng dẫn nền tảng bên dưới. Hai file SQL hợp nhất nằm trong `database/` (`01_soleva_schema.sql` và `02_soleva_data.sql`).

Project Java Maven dùng Java 21 và Spring Boot 3.5.16, package gốc `iuh.fit.soleva`.

- Group ID: `iuh.fit`.
- Artifact ID: `soleva-backend`.
- Version: `0.0.1-SNAPSHOT`.

Đã tích hợp API REST cho tài khoản, catalog, giỏ, đơn hàng, kho, thanh toán/hoàn tiền, hậu mãi, quản trị và trợ lý AI. Cấu hình chung nằm trong `src/main/resources/application.properties`; cấu hình riêng dùng `application-local.properties` với profile `local`. MariaDB giữ nghiệp vụ/tracking/vector, MongoDB giữ lịch sử chatbot đầy đủ. Xem [README chính](../README.md) để chạy toàn bộ dự án và [ACCOUNT_API.md](../docs/backend/ACCOUNT_API.md) cho contract tài khoản.

Đăng ký bằng email nay cần mã OTP gửi qua SMTP; đăng nhập Google có thể bật bằng Client ID/Secret. Với database đã import, chạy script bổ sung bảng OTP trước khi khởi động bản backend này. Xem [SOCIAL_AND_OTP_SETUP.md](../docs/backend/SOCIAL_AND_OTP_SETUP.md) để cấu hình và kiểm tra từng bước.

## Dependencies

Spring Boot parent quản lý phiên bản Spring, Hibernate, JDBC, Flyway, Lombok, Testcontainers và các plugin Maven để các thành viên dùng chung một bộ phiên bản. Những thư viện ngoài BOM được ghim phiên bản trong `properties`; không dùng `LATEST`, khoảng phiên bản hoặc dependency snapshot.

Riêng `commons-lang3.version` được ghi đè thành 3.21.0 vì BOM đang chọn bản 3.17.0 cho dependency gián tiếp; bản mới đã bao gồm các sửa lỗi sau đó của Apache, theo [release notes Commons Lang](https://commons.apache.org/proper/commons-lang/changes.html). Không thêm một dependency trực tiếp chỉ để đổi phiên bản này.

| Nhóm | Dependencies | Mục đích |
|---|---|---|
| API | `spring-boot-starter-web`, `spring-boot-starter-validation` | Spring MVC REST, JSON, upload multipart và kiểm tra request |
| Bảo mật | `spring-boot-starter-security`, `spring-boot-starter-oauth2-client` | Session, phân quyền, CSRF và nền tảng đăng nhập OAuth2/OIDC |
| Dữ liệu | `spring-boot-starter-data-jpa`, `mariadb-java-client` (runtime) | Repository JPA, Hibernate, transaction và MariaDB |
| Lịch sử chat | `spring-boot-starter-data-mongodb` | MongoTemplate và kho lịch sử MongoDB |
| AI | Spring AI OpenAI và MariaDB Vector Store | Chat tương thích OpenAI, Gemini embedding trực tiếp và truy xuất vector |
| Migration | `flyway-core`, `flyway-mysql` (runtime) | Quản lý lịch sử schema MariaDB |
| Email | `spring-boot-starter-mail` | SMTP cho đăng ký, đơn hàng và đặt lại mật khẩu |
| Theo dõi | `spring-boot-starter-actuator` | Health check và thông tin vận hành |
| Tài liệu API | `springdoc-openapi-starter-webmvc-ui` 2.8.17 | OpenAPI và Swagger UI tương thích Boot 3.5 |
| Mapping | MapStruct 1.6.3, Lombok (optional) | Mapping DTO và giảm mã lặp; compiler có processor và binding 0.2.0 cho hai thư viện |
| Xuất dữ liệu | Commons CSV 1.14.1, PDFBox 3.0.8 | Xuất danh sách CSV và phiếu đơn hàng PDF |
| QR | ZXing `core` và `javase` 3.5.4 | Mã hóa nội dung QR và xuất ảnh |
| Kiểm thử (test scope) | Boot Test, Security Test, Boot Testcontainers, Testcontainers JUnit Jupiter và MariaDB | JUnit, Mockito, AssertJ, MockMvc, kiểm thử quyền và tích hợp database |

JSON, logging, BCrypt, JDBC pool và upload đã có qua các starter; không cần thêm thư viện trùng chức năng. Giỏ Guest dùng HttpSession; giỏ tài khoản lưu lựa chọn trong account_carts để khôi phục sau đăng xuất, hết phiên hoặc đổi trình duyệt. Không cần JWT, Redis hoặc Spring Session. Xuất danh sách theo kế hoạch hiện dùng CSV nên chưa thêm thư viện Excel. Upload lưu file dùng Java NIO; gọi dịch vụ ngoài có thể dùng Spring RestClient đã có trong Web starter.

Dependencies chỉ cung cấp công cụ: OAuth cần đăng ký app/callback và kiểm tra riêng từng nhà cung cấp; ZXing tạo ảnh QR, không tự xác nhận thanh toán hay bảo đảm payload VietQR hợp lệ. PDF tiếng Việt cần nhúng font Unicode có quyền sử dụng. Cấu hình Security/CSRF/CORS, giới hạn upload, bảo vệ Actuator/Swagger và chống CSV formula injection phải được hiện thực ở bước viết mã.

## Kiểm tra Maven

Chức năng đăng ký nhận bản tin đã được gỡ khỏi giao diện và API. Bảng newsletter_subscriptions trong schema cũ được giữ để bảo toàn dữ liệu, không còn entity/repository/nghiệp vụ hoạt động. Email bản tin cũ (template ENGAGEMENT) còn trong hàng đợi được đánh dấu FAILED với NEWSLETTER_REMOVED và không gửi; email tài khoản và đơn hàng vẫn xử lý bình thường. Không cần chạy SQL khi cập nhật thay đổi này.

Yêu cầu JDK 21 và Maven 3.6.3 trở lên. Trong `backend/` chạy:

```bash
mvn verify
mvn dependency:tree
```

`mvn verify` chạy các test đủ điều kiện rồi đóng gói executable JAR. Repository đã có integration test MariaDB/MongoDB; cần database riêng và thuộc tính kích hoạt tương ứng. Test thiếu điều kiện được skipped, không phải đã đạt. Xem [báo cáo tích hợp](../docs/INTEGRATION_CHECK_20261128.md) để biết kết quả và giới hạn. Có thể dùng `.\mvnw.cmd` thay `mvn` trên Windows.

Sau khi tạo schema và đặt biến môi trường, chạy `mvn spring-boot:run` hoặc executable JAR trong `target/`.

## Mở bằng IntelliJ IDEA

Mở `backend/pom.xml` và chọn mở dưới dạng project Maven, hoặc liên kết file này trong cửa sổ Maven của repository hiện có. Chọn Project SDK là JDK 21. Source root là `src/main/java`; test source root là `src/test/java`.

## Giỏ khách vãng lai và khuyến mãi theo đợt

Khách chưa đăng nhập được xem, thêm, sửa, xóa giỏ và thử mã giảm giá trong HttpSession. Khi đăng nhập, giỏ tài khoản trống nhận giỏ Guest; nếu đã có sản phẩm thì gộp cả hai, cộng số lượng cùng variantId và giữ các dòng khác. Chỉ gộp một lần, không chuyển giỏ của tài khoản trước khi đổi tài khoản. Giỏ đã đăng nhập được lưu theo tài khoản trong database, giữ lại sau đăng xuất/hết phiên. Trang `/thanh-toan` và API tạo đơn/báo giá đặt hàng yêu cầu đăng nhập. Giá, tồn và hạn mức mã giảm giá luôn được kiểm tra lại trước khi đặt đơn.

Admin vào **Khuyến mãi → Ưu đãi theo đợt** để thêm, sửa, bật/tắt hoặc xóa đợt, chọn sản phẩm và thời gian hiệu lực. Có thể giảm phần trăm (1–99%) hoặc số tiền trên mỗi sản phẩm. Nếu nhiều đợt trùng nhau, áp dụng giá thấp nhất, không cộng dồn các đợt. Mã giảm giá đơn hàng hiện có vẫn áp dụng riêng trên tiền hàng sau ưu đãi sản phẩm. Đơn đã tạo giữ giá chụp tại thời điểm đặt hàng; sửa/xóa ưu đãi không sửa các đơn cũ.

Database mới chỉ cần chạy hai file chính theo thứ tự: `database/01_soleva_schema.sql` rồi `database/02_soleva_data.sql`. File 01 đã gộp cấu trúc đến V25 (chỉ giữ 2 vai trò `CUSTOMER` và `ADMIN`, gồm khuyến mãi, đổi hàng tối đa 2 lần, hậu mãi, ảnh minh chứng và vận đơn shipper, chat hỗ trợ trực tiếp với quản trị viên, thông tin ngân hàng nhận hoàn, giữ đơn QR 24h, khiếu nại và bộ đếm mã sản phẩm). Không chạy riêng các migration đã hợp nhất cho database mới. Admin quản lý ưu đãi, đơn hàng và hậu mãi trực tiếp từ giao diện quản trị.

Luồng thêm sản phẩm gồm **Thông tin → Màu, size và tồn kho → Ảnh và mở bán**. `POST /api/v1/admin/products/code-reservations` (ADMIN, có CSRF) trả `201 {"code":"SVL-000001"}` và giữ một số mã mới mà không tạo sản phẩm nháp. Bộ đếm khóa trong transaction để nhiều quản lý nhận mã khác nhau, tiếp tục sau mã `SVL-*` dạng số đã có. Đóng form có thể bỏ qua số; không đặt lại bộ đếm khi xóa sản phẩm. Mã tùy nhập vẫn được kiểm tra trùng như trước. Giao diện gợi ý danh mục đang lọc, SKU theo màu/size, mẫu tiếp theo chưa có và mô tả từ thông tin đã nhập; người dùng có thể sửa các gợi ý. Giá và tồn thực tế do quản lý xác nhận.

Database đang có dữ liệu và Flyway tắt: chạy riêng `src/main/resources/db/migration/V16__catalog_code_sequences.sql` trên schema `soleva`, sau đó khởi động lại backend. Script chỉ tạo bộ đếm, có thể chạy lại mà không đặt lại số đã cấp; không import lại file 01/02. Nếu Flyway đang bật, để Flyway áp dụng V16.

Biểu mẫu tài khoản nhận hoàn dùng migration `V17__refund_bank_accounts.sql`. Máy đang có dữ liệu và Flyway tắt chạy riêng V17 rồi khởi động lại backend; không import lại schema nền. Khách mở **Tài khoản → Đơn hàng → Xem chi tiết → Thanh toán và hoàn tiền** khi có khoản PENDING để nhập ngân hàng, số tài khoản và tên chủ tài khoản. Chỉ chủ đơn được sửa khi khoản còn chờ; ADMIN đọc và xác nhận chuyển hoàn trong mục Hoàn tiền. Mỗi khoản hoàn giữ thông tin riêng, có version để chặn sửa/xác nhận từ dữ liệu cũ. Xem contract ở [PAYMENT_SETUP.md](../docs/backend/PAYMENT_SETUP.md).

Database đã có dữ liệu và thiếu hai bảng khuyến mãi: chạy `src/main/resources/db/migration/V9__product_promotions.sql` trên schema `soleva` trước khi chạy backend mới. Không import lại schema nền vào database đang sử dụng. Nếu đã quản lý Flyway thì áp dụng V9 qua luồng migration hiện có; cấu hình mặc định của dự án vẫn tắt Flyway.

## Yêu cầu đổi hàng

Database V22: sao lưu và chạy riêng `src/main/resources/db/migration/V23__exchange_automatic_receipt.sql` để cho phép ghi lịch sử của hệ thống và bổ sung chỉ mục tìm yêu cầu đến hạn. Database đã có cấu trúc đến V21: sao lưu, chạy riêng `src/main/resources/db/migration/V22__exchange_delivery_and_repeat.sql` rồi V23, sau đó khởi động lại backend nếu Flyway đang tắt. Không import lại schema/dữ liệu trên database đang sử dụng. Database cũ hơn cần nâng cấp các migration còn thiếu theo thứ tự. Hệ thống chỉ có `CUSTOMER`, `ADMIN` và khách vãng lai.

Khách vào **Tài khoản → Đơn hàng → Chi tiết → Đổi hàng và theo dõi giao hàng đổi**. Đơn phải hoàn thành, đã thu tiền và chưa hoàn tiền toàn bộ. Chỉ đổi size/màu cùng sản phẩm, không thu chênh lệch. Hỗ trợ tối đa 2 lần đổi cho mỗi sản phẩm (`soleva.after-sales.max-exchanges-per-item=2`): sau khi nhận hàng đổi lần 1, thời hạn 14 ngày (`soleva.after-sales.window-days`) bắt đầu lại để đổi tiếp tối đa 1 lần nữa cho đúng số lượng vừa nhận; sau khi hoàn tất lần 2, chuỗi đó không còn đổi tiếp được nữa (nhưng vẫn được trả hàng hoàn tiền trong hạn 14 ngày). Sản phẩm chưa đổi vẫn tính từ ngày hoàn thành đơn gốc; việc nhận một đôi không gia hạn các đôi khác.

Admin mở `/admin/hau-mai?tab=exchange`: **Chờ duyệt → Chờ nhận hàng cũ → Đang giao hàng đổi → Khách đã nhận hàng đổi** (`REQUESTED → APPROVED → SHIPPING → COMPLETED`). Duyệt giữ hàng 7 ngày; khách nhập vận đơn gửi hàng cũ được gia hạn giữ 14 ngày. Admin xác nhận đã nhận/kiểm tra hàng cũ, nhập hãng vận chuyển và mã vận đơn mới rồi gửi hàng thay thế. Khi shipper lấy/giao đôi mới, hệ thống cập nhật qua webhook shipper (`PICKED_UP → DELIVERED`) hoặc Admin bấm xác nhận thủ công ngay trên thẻ xử lý (`POST /api/v1/admin/exchanges/{id}/confirm-pickup`, `POST /api/v1/admin/exchanges/{id}/confirm-delivered`), ngoài ra khách vẫn có thể bấm **Tôi đã nhận hàng đổi**. Nếu khách quên, hệ thống tự xác nhận sau 14 ngày từ `outbound_shipped_at` của lần gửi gần nhất, chỉ khi vẫn ở `SHIPPING` và chưa có `received_at`. `DELIVERY_FAILED` không tự hoàn tất; gửi lại đặt mốc mới. Lịch sử tự xác nhận ghi người xử lý “Hệ thống”, không gán thao tác cho khách/admin. Mốc nhận hàng tự động là thời điểm gửi + 14 ngày, kể cả khi backend chạy lại muộn; thời hạn đổi tiếp 14 ngày tính từ mốc đó. Tác vụ kiểm tra mỗi 60 giây (`soleva.after-sales.exchange-auto-confirm-delay-ms`), cần bật lịch chạy nền `soleva.orders.scheduling` (mặc định bật). Xác nhận không cập nhật tồn kho lần nữa. Nếu giao thất bại, admin ghi lý do (`DELIVERY_FAILED`) rồi cập nhật vận đơn để gửi lại, không xuất kho lần nữa. Vận đơn được ghi nhận thủ công, chưa đồng bộ hãng vận chuyển. Ghi chú bắt buộc khi từ chối hoặc ghi nhận giao thất bại.

Mỗi lần nhận hàng là một nguồn số lượng riêng: `source_exchange_id` liên kết lần nhận trước, `source_variant_id` lưu đúng size/màu khách gửi lại, `received_at` làm mốc 14 ngày, `outbound_shipped_at` lưu ngày gửi thay thế. Yêu cầu đổi/trả đang xử lý cùng chia sẻ số lượng còn lại của nguồn đó. Đổi một phần không sửa snapshot đơn gốc. Xuất hàng thay thế và nhập hàng cũ đủ điều kiện chỉ thực hiện một lần khi gửi; xác nhận nhận hàng chỉ cập nhật trạng thái/lịch sử. Trả hàng sau đổi lưu `return_variant_id` để nhập đúng size vào kho và hoàn theo giá thực trả của đơn gốc.

API mới: `GET /api/v1/me/exchanges/holdings?orderId=...` trả toàn bộ nguồn hàng còn được đổi, độc lập phân trang lịch sử; options/create nhận `sourceExchangeId` cho lần đổi tiếp; `POST /api/v1/me/exchanges/{id}/received` nhận `{ "version": ... }`, kiểm tra chủ đơn, CSRF và phiên bản. Yêu cầu cũ đã hoàn tất trước V22 giữ trạng thái đóng, dùng ngày hoàn tất cũ làm mốc nhận hàng.

Kiểm thử tích hợp: `ExchangeDeliveryIntegrationTest`, `StaffExchangeIntegrationTest`, `AfterSalesIntegrationTest` chỉ chạy trên schema tạm tương ứng `soleva_exchange_delivery_test_<10 ký tự hex>`, `soleva_staff_exchange_test_<10 ký tự hex>`, `soleva_after_sales_test_<10 ký tự hex>`. Kiểm tra đổi nhiều lần, chia số lượng, trả đúng biến thể, quyền nhận hàng, phiên bản, giao lại và tồn kho. Giao diện: `npm run test:exchanges`, `npm run build`, `npm run lint`.

## Duyệt đơn và yêu cầu hủy / đổi / trả / hoàn tiền

Database đã có V10: chạy `src/main/resources/db/migration/V13__after_sales_requests.sql` trên `soleva`, sau đó khởi động lại backend. Migration thêm hai bảng yêu cầu/lịch sử, loại lịch sử kho RETURN_RECEIVED và trạng thái thanh toán PARTIALLY_REFUNDED; không thay thế dữ liệu hiện có.

Admin mở **Hủy / Đổi / Trả** (`/admin/hau-mai`). Trang có năm mục: đơn cần duyệt, yêu cầu hủy, đổi hàng, trả hàng và hoàn tiền. Mục đơn cần duyệt dùng chung bộ lọc để xem mọi trạng thái và chi tiết đơn; trang Đơn hàng riêng đã được gộp vào đây. Link cũ `/admin/don-hang` chuyển về trang chung và giữ bộ lọc. ADMIN duyệt/từ chối, xác nhận tiếp nhận hàng và xác nhận khoản tiền đã hoàn (đối soát thủ công: ứng dụng không tự chuyển tiền ngân hàng).

Khách mở **Tài khoản → Đơn hàng → Chi tiết**:

- **Hủy đơn hàng** khi đơn còn chờ xác nhận: khách nhập lý do và xác nhận, hệ thống hủy ngay, hoàn tồn và hoàn lượt coupon. Nếu đã thu tiền, hệ thống lập khoản chờ quản lý xác nhận hoàn tiền; không tự chuyển tiền ngân hàng.
- **Gửi yêu cầu hủy** khi đơn đã được xác nhận nhưng chưa giao: đơn và tồn kho giữ nguyên cho đến khi ADMIN duyệt. Từ chối hoặc khách rút yêu cầu giữ nguyên đơn. Yêu cầu hủy đang chờ phải được xử lý trước khi chuyển trạng thái đơn. Cả API `/me/after-sales` và `/me/orders/{id}/cancel` đều chọn hủy ngay hay chờ duyệt theo trạng thái được khóa tại thời điểm xử lý; đơn đã giao vận hoặc kết thúc không được hủy. Nếu cửa hàng xác nhận đơn trong lúc khách đang nhập lý do, kết quả sẽ chuyển thành yêu cầu chờ duyệt.
- **Trả sản phẩm / Hoàn tiền** khi đơn hoàn thành và đã thu tiền: chọn dòng hàng và số lượng, nhập lý do. Có thể gửi nhiều yêu cầu cho các dòng/số lượng còn lại. Số lượng đang chờ, đã nhận trả hoặc đã yêu cầu/hoàn tất đổi dùng chung hạn mức của số lượng đã mua.
- Trả hàng đi qua REQUESTED → APPROVED → COMPLETED; REQUESTED/APPROVED có thể bị từ chối, khách chỉ rút được REQUESTED. Hoàn tất bắt buộc xác nhận đã nhận và kiểm tra hàng, chỉ nhập lại kho khi hàng còn bán được, rồi lập khoản chờ hoàn.
- Khoản hoàn tính từ giá snapshot thực trả, phân bổ giảm giá toàn đơn theo giá trị dòng hàng. Các khoản phân bổ làm tròn xuống VND; phần dư được bù ở lần trả hết số lượng của dòng. Tổng tiền hoàn không vượt giá trị hàng đã trả; không hoàn phí vận chuyển. Không dùng giá bán hiện tại để tính hoàn.
- Lịch sử hiển thị kết quả, ghi chú và trạng thái khoản hoàn. Hoàn tiền một phần xong và không còn khoản chờ chuyển sang PARTIALLY_REFUNDED; hoàn đủ tiền thanh toán chuyển REFUNDED. Tổng chi tiêu khách hàng trừ các khoản đã hoàn.

Kiểm tra tích hợp `AfterSalesIntegrationTest` chỉ bật khi `soleva.test.url` trỏ tới `soleva_after_sales_test_<10 ký tự hex>`. Chạy trên database tạm riêng; có kiểm tra phân quyền, tiền hoàn sau coupon, chống xử lý lặp và đổi/trả đồng thời.

### Giả lập Shipper / ĐVVC qua Webhook (Postman)

- Sau khi Admin duyệt đơn `CONFIRMED`, bấm **Tạo vận đơn & Gọi shipper lấy hàng** (`POST /api/v1/admin/orders/{id}/shipment`) để sinh mã vận đơn (VD: `GHN12345678`); đơn giữ nguyên `CONFIRMED` chờ bưu tá tới lấy.
- Bắn `POST /api/v1/webhooks/shipping` từ Postman (miễn CSRF, header `Authorization: Apikey soleva-shipper-dev-key-2026` hoặc `X-Shipping-Key: soleva-shipper-dev-key-2026`, cấu hình qua `SHIPPING_WEBHOOK_API_KEY`):
  - **Đơn hàng gốc**:
    - `PICKED_UP`: `{"trackingCode":"GHN12345678","event":"PICKED_UP","note":"Bưu tá đã nhận kiện hàng"}` (`CONFIRMED → SHIPPING`).
    - `DELIVERED`: `{"trackingCode":"GHN12345678","event":"DELIVERED","codCollectedAmount":1065000}` (với đơn COD truyền đúng số tiền thu hộ để tự chốt `PAID` + `COMPLETED`; đơn QR bỏ trống `codCollectedAmount`).
    - `RETURNED_TO_SHOP`: `{"trackingCode":"GHN12345678","event":"RETURNED_TO_SHOP","note":"Khách từ chối nhận hàng"}` (`SHIPPING → CANCELLED`, hoàn tồn kho, hoàn voucher và lập khoản chờ hoàn nếu đã trả QR).
  - **Đổi / Trả hàng & Ảnh minh chứng (V25)**:
    - Khách bắt buộc tải 1–5 ảnh qua `POST /api/v1/me/after-sales/evidence-images` (`multipart/form-data`, key ảnh lưu trong `evidence_images_json` và đọc tại `/api/v1/media/{key}`).
    - Chiều về (Khách → Shop): không dùng webhook shipper. Trả hàng 3 bước (*Duyệt → Nhận & kiểm hàng trả → Hoàn tiền*); Đổi hàng tách riêng Bước 2 **Nhận & kiểm đôi cũ** (`POST /api/v1/admin/exchanges/{id}/confirm-return`) khỏi Bước 3 **Tạo đơn chiều đi gửi đôi mới** (`POST /api/v1/admin/exchanges/{id}/process` với `status=SHIPPING`, để trống `outboundTrackingCode` để tự sinh mã).
    - Chiều đi gửi đôi đổi mới (`Chiều đi · Shop → Khách`, `outboundTrackingCode`): bắn webhook `PICKED_UP` → `IN_TRANSIT`, `DELIVERED` → tự chốt `COMPLETED` (`received_at` = hiện tại), `RETURNED_TO_SHOP` → `DELIVERY_FAILED` (hoặc Admin xác nhận thủ công qua `confirm-pickup` / `confirm-delivered`). Nếu gửi mã vận đơn chiều về vào `/api/v1/webhooks/shipping`, API trả `400 RETURN_WEBHOOK_DISABLED`.

## Cấu hình MariaDB

Giỏ tài khoản lưu trong `account_carts`: đăng nhập thường hoặc Google đều gộp giỏ Guest với giỏ đã lưu. Cùng variantId cộng số lượng; khác màu/size giữ thành dòng riêng. Khi cả hai giỏ có sản phẩm, giữ mã giảm giá của giỏ tài khoản nếu đã chọn, nếu chưa có thì nhận mã của Guest; không cộng dồn hai mã. Giỏ tài khoản trống nhận mã của giỏ Guest. Giá/tồn và báo giá được kiểm tra lại. Nếu gộp vượt tồn hoặc giới hạn 999 sản phẩm mỗi dòng/100 biến thể, giữ các lựa chọn và chặn thanh toán để khách giảm số lượng hoặc xóa bớt; không âm thầm cắt số lượng. Đăng nhập lại không gộp lặp và đổi tài khoản không mang theo giỏ tài khoản trước. Máy đang dùng V11 chạy `src/main/resources/db/migration/V12__account_carts.sql` một lần nếu Flyway tắt; không import lại schema. Migration V21 gỡ bỏ quyền nhân viên `STAFF` để chỉ giữ `CUSTOMER` và `ADMIN`.

`application.properties` không lưu mật khẩu hoặc địa chỉ production. Trước khi chạy backend, đặt các biến môi trường sau:

| Biến | Bắt buộc | Giá trị mặc định | Ý nghĩa |
|---|---|---|---|
| `DB_URL` | Không khi chạy local | `jdbc:mariadb://localhost:3306/soleva` | JDBC URL đầy đủ; khi dùng MariaDB Cloud thêm tham số TLS theo thông tin nhà cung cấp, ví dụ `?sslMode=verify-full` |
| `DB_USERNAME` | Không khi chạy local | `soleva` | Tài khoản ứng dụng có quyền tối thiểu trên schema SOLEVA |
| `DB_PASSWORD` | Có | Không có | Mật khẩu database; không commit vào Git |
| `DB_MAX_POOL_SIZE` | Không | `10` | Số kết nối tối đa trong HikariCP |
| `DB_MIN_IDLE` | Không | `0` | Cho phép dịch vụ cloud thu hồi kết nối nhàn rỗi |
| `DB_IDLE_TIMEOUT_MS` | Không | `60000` | Thời gian giữ kết nối nhàn rỗi |
| `DB_CONNECTION_TIMEOUT_MS` | Không | `30000` | Thời gian chờ lấy kết nối |
| `FLYWAY_ENABLED` | Không | `false` | Chỉ bật sau khi đã baseline schema MariaDB có sẵn và bổ sung migration |

Hai file SQL MariaDB hợp nhất nằm trong `database/`: `01_soleva_schema.sql` (tạo database `soleva` và đủ 42 bảng, chạy **một lần vào database trống**) và `02_soleva_data.sql` (nạp toàn bộ dữ liệu cửa hàng mẫu, 200 mẫu Biti's `BT-*` và tồn kho demo, an toàn khi chạy lặp lại). Để tải 393 ảnh thật vào `uploads/catalog/theo-danh-muc/`, chạy `node backend/scripts/build-real-catalog.mjs --materialize` rồi `.\output\catalog-200\install-images.ps1 -ProjectRoot .`. Hibernate kiểm tra schema bằng `ddl-auto=validate` và không tự tạo/sửa bảng. Flyway vẫn tắt cho đến khi nhóm thống nhất baseline/migration. Dùng database riêng cho development/test. Xem thêm [hướng dẫn setup cho thành viên](../docs/TEAM_SETUP.md).

## Cấu trúc

```text
backend/
  pom.xml
  src/
    main/
      java/iuh/fit/soleva/
        core/
          dto/
          entity/
          model/
          repository/
          service/
        infrastructure/
          config/
          security/
          mail/
          storage/
          mapper/
        presentation/
          controller/
          exception/
      resources/
    test/
      java/iuh/fit/soleva/
      resources/
```

Backend dùng ba nhóm package theo tầng, gần cấu trúc học trên lớp. Một số package dành cho phần việc khác vẫn còn `.gitkeep`.

| Package | Trách nhiệm khi hiện thực |
|---|---|
| `core.entity` | Entity JPA như User, Product, ProductVariant, Order và OrderItem |
| `core.dto` | Request/response của tài khoản, catalog, giỏ và đơn hàng |
| `core.model` | Model không ánh xạ database, ví dụ Cart/CartItem lưu trong HttpSession |
| `core.repository` | Interface Spring Data JPA truy cập MariaDB |
| `core.service` | Validation nghiệp vụ, tính tiền, tồn kho, đặt hàng và transaction |
| `infrastructure.config` | Cấu hình ứng dụng, DataSource theo môi trường, CORS và các bean dùng chung |
| `infrastructure.security` | Spring Security, xác thực Session, CSRF và phân quyền |
| `infrastructure.mail` | Adapter SMTP/worker gửi email sau commit |
| `infrastructure.storage` | Lưu, đọc và dọn ảnh/tệp theo cấu hình |
| `infrastructure.mapper` | Chuyển đổi entity/model và DTO; không xử lý nghiệp vụ |
| `presentation.controller` | REST controller nhận request, gọi service và trả response |
| `presentation.exception` | Chuyển exception/validation/security error sang lỗi HTTP thống nhất |

Nhóm vẫn phân công theo chức năng, nhưng các lớp được đặt trong package tầng chung. Ví dụ `AuthController` thuộc `presentation.controller`, còn `AccountService` thuộc `core.service`.

Luồng dự kiến: React -> REST controller -> service -> repository -> MariaDB. React đảm nhiệm giao diện phía client; Spring MVC REST API trả JSON. Đây là kiến trúc phân lớp với frontend riêng, không có bước Spring ViewResolver render trang React. Trong báo cáo ghi rõ “React kết hợp Spring MVC REST API, backend tổ chức theo tầng”.

`core.repository` là tầng truy cập dữ liệu. Spring Boot quản lý DataSource/EntityManager; không cần lớp tự mở kết nối hoặc `persistence.xml`. Giỏ Guest ở Session; AccountCartRepository lưu lựa chọn của giỏ tài khoản vào account_carts.

Cấu trúc source/resources tuân theo [quy ước Maven](https://maven.apache.org/guides/introduction/introduction-to-the-standard-directory-layout.html). Việc hiện thực tiếp theo theo `../docs/BACKEND_PLAN.md`.

Nguồn đối chiếu phiên bản: [Spring Boot 3.5 và Java](https://docs.spring.io/spring-boot/3.5/system-requirements.html), [MariaDB Connector/J](https://mariadb.com/docs/connectors/mariadb-connector-j/about-mariadb-connector-j), [Flyway MariaDB](https://documentation.red-gate.com/flyway/reference/database-driver-reference/mariadb), [Testcontainers MariaDB](https://java.testcontainers.org/modules/databases/mariadb/), [springdoc v2 và bảng tương thích](https://springdoc.org/v2/), [MapStruct và Lombok](https://mapstruct.org/documentation/stable/reference/html/), [PDFBox](https://pdfbox.apache.org/download.html). Các phiên bản do Spring Boot BOM quản lý được giữ đồng bộ với Spring Boot 3.5.16.

## Lịch sử chatbot MongoDB

Lịch sử đầy đủ được lưu riêng trong MongoDB; MariaDB tiếp tục giữ dữ liệu bán hàng, tracking, vector và bộ nhớ làm việc 20 tin. Xem hướng dẫn tại [docs/AI_CHAT_HISTORY.md](../docs/AI_CHAT_HISTORY.md). Máy đã có dữ liệu chỉ chạy migration V11 một lần nếu Flyway tắt; không import lại schema. Máy mới dùng SQL schema đã hợp nhất và cấu hình MONGODB_URI.
