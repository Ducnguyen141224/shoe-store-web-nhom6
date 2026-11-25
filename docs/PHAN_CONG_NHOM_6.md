# Phân công nhiệm vụ nhóm 6

**Đề tài:** Website giới thiệu và bán giày dép SOLEVA. **Nhóm:** 6. **Ngày lập:** 14/10/2026. **Cập nhật cấu trúc:** 15/10/2026.

Nhóm phát triển website bán giày dép SOLEVA với frontend React và backend Java Spring Boot, Maven, MariaDB. Mỗi thành viên phụ trách 8 nhóm đầu việc, gồm backend, tích hợp giao diện và kiểm thử phần mình. Nguyễn Văn Đức ưu tiên luồng mua hàng và xử lý đơn hàng. Các đầu việc dưới đây là kế hoạch thực hiện, không phải kết quả đã hoàn thành.

Backend tổ chức theo tầng core, infrastructure và presentation. Các thành viên phụ trách chức năng riêng nhưng dùng chung package tầng; React đảm nhiệm giao diện client, backend cung cấp Spring MVC REST API trả JSON.

## Bảng phân công tổng quan

| Họ và tên | MSSV | Chức năng phụ trách chính |
| --- | --- | --- |
| Nguyễn Văn Đức | 23648601 | Checkout, tính tiền và đơn hàng |
| Lê Văn Nguyên | 23669691 | Danh mục, sản phẩm và biến thể |
| Nguyễn Văn Nam | 23644171 | Tài khoản phân quyền và email |
| Ông Nhựt Nam | 23642001 | Giỏ Session và khuyến mãi |
| Nguyễn Vũ Thành | 23667451 | Tồn kho thanh toán và thống kê |

## Các chức năng cần ưu tiên

- Đặt hàng thật: transaction, snapshot, chống đơn trùng và bảo vệ dữ liệu đơn của khách.
- Admin sửa số lượng từng dòng đơn: kiểm tra tồn và tính lại tổng tiền.
- Sản phẩm và biến thể: SKU duy nhất, tổ hợp màu-size hợp lệ, ảnh và giá thực.
- Giỏ hàng bằng Session: thêm, sửa, xóa và giữ giỏ khi đăng nhập.
- Đăng ký và xác thực: mật khẩu băm, CSRF, phân quyền Guest/Customer/Admin.
- Email đăng ký và đặt hàng: gửi sau lưu thành công, theo dõi lỗi và retry.
- Tồn kho theo SKU: không bán vượt tồn, hoàn tồn đúng một lần khi hủy.
- Ràng buộc xóa: không xóa sản phẩm đã bán, danh mục còn sản phẩm hoặc khách đã có đơn.

**Ưu tiên:** P0 là cốt lõi; P1 hoàn thiện các chức năng quan trọng đã có trên giao diện. Mỗi thành viên có 8 nhóm đầu việc; tổng cộng 40 nhóm.

## Nguyễn Văn Đức 23648601

**Phạm vi:** Checkout, tính tiền và đơn hàng. **Package dùng chung:** `presentation.controller; core.dto, core.entity, core.repository, core.service; infrastructure.mapper`.

**Giao diện liên quan:** CheckoutPage, OrderSuccessPage, OrdersPage, OrdersAdminPage; phối hợp CheckoutForm.

| Mã | Ưu tiên | Nhiệm vụ | Kết quả và tiêu chí kiểm tra |
| --- | --- | --- | --- |
| D01 | P0 | Báo giá checkout và tổng tiền | Tính subtotal, giảm giá, phí ship và total phía server bằng BigDecimal. Giỏ và checkout dùng cùng kết quả; giá hoặc giỏ thay đổi thì yêu cầu xác nhận báo giá mới. |
| D02 | P0 | Mô hình đơn hàng và snapshot | Thiết kế Order, OrderItem, mã đơn duy nhất, địa chỉ và tên/SKU/màu/size/giá tại thời điểm đặt. Sửa sản phẩm sau mua không làm thay đổi lịch sử đơn. |
| D03 | P0 | Tạo đơn trong transaction | Chỉ người đã đăng nhập với giỏ không rỗng được đặt. Lưu đơn, chi tiết, trừ tồn, ghi email outbox nhất quán; lỗi giữa chừng rollback và giữ giỏ; commit xong mới dọn giỏ. |
| D04 | P0 | Chống tạo đơn trùng | Dùng Idempotency-Key và phiên bản giỏ. Double click hoặc retry sau mất response trả lại cùng đơn; không trừ kho hoặc ghi sự kiện xác nhận hai lần. |
| D05 | P0 | Admin sửa số lượng trong đơn | Sửa từng dòng khi đơn chưa giao và chưa thanh toán. Kiểm tra số nguyên dương, chênh tồn và version; giữ đơn giá snapshot, tính lại thành tiền, voucher, phí ship và tổng đơn. |
| D06 | P1 | Danh sách và trạng thái đơn | API danh sách/chi tiết cho khách và Admin; bảo vệ chủ sở hữu. Chuyển trạng thái đúng luồng, ghi lịch sử và allowedActions; trang thành công reload vẫn xem được đơn thật. |
| D07 | P1 | Hủy đơn và mua lại | Hủy theo trạng thái/quyền, hoàn tồn một lần và điều phối hoàn tiền nếu đã trả. Mua lại đối chiếu giá/tồn hiện tại, báo rõ biến thể không khả dụng rồi mới thêm vào giỏ. |
| D08 | P0 | Tích hợp và kiểm thử luồng mua | Nối các màn hình checkout, success và đơn hàng với API. Có test giỏ trống, thiếu tồn, giá đổi, rollback, retry và sửa số lượng; demo mua thành công, xem đơn và Admin xử lý đơn. |

**Bàn giao:** API báo giá và đơn hàng; migration orders/order_items/history/idempotency; tích hợp màn hình; test giao dịch và bộ dữ liệu demo.

**Phối hợp:** Nhận giỏ từ Nhựt Nam, giá/biến thể từ Nguyên, người dùng và email từ Văn Nam, tồn kho/thanh toán từ Thành. Đức điều phối transaction tạo, sửa và hủy đơn; các phần chức năng khác cung cấp service có contract rõ ràng.

## Lê Văn Nguyên 23669691

**Phạm vi:** Danh mục, sản phẩm và biến thể. **Package dùng chung:** `presentation.controller; core.dto, core.entity, core.repository, core.service; infrastructure.mapper, infrastructure.storage`.

**Giao diện liên quan:** HomePage/BestSellers, ProductsPage, ProductDetailPage, ProductsAdminPage, CategoriesAdminPage; tái dùng ProductVariantBuilder.

| Mã | Ưu tiên | Nhiệm vụ | Kết quả và tiêu chí kiểm tra |
| --- | --- | --- | --- |
| N01 | P0 | Quản lý danh mục | API xem, tìm kiếm, thêm, sửa, ẩn/hiện và xóa danh mục. Mã/slug không trùng; từ chối xóa nếu còn sản phẩm tham chiếu, kể cả sản phẩm đang ẩn. |
| N02 | P0 | Quản lý sản phẩm | CRUD tên, mã, slug, mô tả, chất liệu, giới tính và giá. Tách draft/active/inactive khỏi badge; không xóa sản phẩm đã có trong đơn; publish phải đủ dữ liệu cần thiết. |
| N03 | P0 | Màu size và ma trận biến thể | Danh mục màu/size lấy từ API; SKU và tổ hợp sản phẩm-màu-size duy nhất. ProductVariantBuilder gửi dữ liệu về form cha; khởi tạo tồn đi qua service của Thành. |
| N04 | P0 | Danh sách tìm kiếm và bộ lọc | Phân trang, tìm tên/mã, lọc danh mục/giới tính/màu/size/giá và sắp xếp. Màu+size phải khớp cùng biến thể; kết quả phân trang ổn định và có trạng thái rỗng/lỗi. |
| N05 | P0 | Chi tiết sản phẩm và chọn biến thể | Trả gallery, variantId, màu, size, đơn giá và khả dụng thực. Khách chọn đúng tổ hợp trước khi thêm giỏ; cập nhật ảnh và size còn hàng theo màu đã chọn. |
| N06 | P1 | Upload và quản lý ảnh | PNG/JPEG/WebP tối đa 8 MB mỗi ảnh, kiểm tra nội dung file và đường dẫn. Lưu nhiều ảnh/ảnh chính/thứ tự; ảnh đã dùng trong snapshot đơn phải còn xem được. |
| N07 | P1 | Đánh giá và nội dung hỗ trợ | Đánh giá chỉ từ dòng hàng thuộc khách trong đơn hoàn thành; kiểm tra sao, nội dung và chống trùng. Cung cấp bảng size/trang chính sách với nội dung thống nhất của nhóm. |
| N08 | P0 | Tích hợp và kiểm thử catalog | Nối storefront và Admin vào API, bỏ mock nghiệp vụ đã có API. Test mã/SKU trùng, tổ hợp sai, xóa có tham chiếu, publish thiếu dữ liệu; demo tạo sản phẩm rồi mua đúng variant. |

**Bàn giao:** API catalog/thuộc tính/ảnh; migration danh mục, sản phẩm, biến thể và ảnh; seed giày mẫu; màn hình quản trị/cửa hàng nối API; test ràng buộc.

**Phối hợp:** Nguyên quản lý thông tin định danh biến thể; Thành quản lý thay đổi tồn kho. Cung cấp variantId/SKU ổn định cho Nhựt Nam và Đức, không để các màn hình tự tạo biến thể bằng tên màu và size.

## Nguyễn Văn Nam 23644171

**Phạm vi:** Tài khoản phân quyền và email. **Package dùng chung:** `presentation.controller, presentation.exception; core.dto, core.entity, core.repository, core.service; infrastructure.config, infrastructure.security, infrastructure.mail`.

**Giao diện liên quan:** AuthPage/NeumorphicAuth, AccountPage, AccountNav, CustomersAdminPage; AuthProvider và bảo vệ route.

| Mã | Ưu tiên | Nhiệm vụ | Kết quả và tiêu chí kiểm tra |
| --- | --- | --- | --- |
| A01 | P0 | Nền tảng và cấu hình chung | Bổ sung Spring Boot vào khung Maven, cấu hình môi trường MariaDB/CORS và lỗi API chuẩn. Thống nhất migration với cả nhóm; không commit mật khẩu, secret hay URL production vào component. |
| A02 | P0 | Đăng ký tài khoản | Nhận họ tên, email, điện thoại và mật khẩu/xác nhận. Validate server, email chuẩn hóa duy nhất, băm mật khẩu; đăng ký chỉ tạo CUSTOMER và ghi yêu cầu email. Không yêu cầu địa chỉ khi đăng ký. Khách hàng có thể bổ sung địa chỉ trong hồ sơ tài khoản; địa chỉ giao hàng bắt buộc phải được cung cấp hoặc xác nhận khi đặt hàng. |
| A03 | P0 | Đăng nhập đăng xuất Session | Xác thực bằng Spring Security, me endpoint, cookie và CSRF đúng. Login đổi session ID nhưng giữ giỏ; logout/hết phiên dọn cache cá nhân và lấy token phù hợp. |
| A04 | P0 | Phân quyền và bảo vệ tài khoản | Guest/Customer không truy cập API Admin; ADMIN được mua hàng. Khóa tài khoản phải ảnh hưởng phiên cũ; frontend guard hỗ trợ điều hướng nhưng server vẫn kiểm tra quyền. |
| A05 | P0 | Hồ sơ và quản trị khách hàng | Xem/sửa profile; Admin tra cứu, cập nhật, khóa/mở và tạo lời mời khách mới. Không trả password/hash; từ chối xóa khách đã có bất kỳ đơn hàng nào. |
| A06 | P0 | Email đăng ký và xác nhận đơn | SMTP cấu hình ngoài source; outbox và worker retry dùng chung. Đăng ký/đặt hàng thành công tạo đúng email; SMTP lỗi không làm mất tài khoản hoặc đơn đã commit. |
| A07 | P1 | Đổi quên mật khẩu và email | Đổi mật khẩu kiểm tra mật khẩu hiện tại; reset token ngẫu nhiên, có hạn, dùng một lần và không log token rõ. Email mới cần xác minh; thu hồi phiên theo chính sách thống nhất. |
| A08 | P0 | Tích hợp và kiểm thử tài khoản | Nối đúng NeumorphicAuth đang được route dùng, account và admin khách hàng. Test email trùng, sai login, thiếu CSRF, gọi Admin trái quyền, tài khoản khóa, reset token dùng lại và mail lỗi. |

**Bàn giao:** Cấu hình Spring Boot/Security; API xác thực/tài khoản/khách hàng; migration user/role/token/outbox; email template; test quyền/Session; hướng dẫn môi trường.

**Phối hợp:** Chốt mẫu lỗi API, CSRF/cookie và DTO người dùng với cả nhóm. Phối hợp Nhựt Nam giữ giỏ khi login; cung cấp notification service để Đức ghi email xác nhận đơn sau commit.

## Ông Nhựt Nam 23642001

**Phạm vi:** Giỏ Session và khuyến mãi. **Package dùng chung:** `presentation.controller; core.dto, core.model, core.entity, core.repository, core.service; infrastructure.mapper`.

**Giao diện liên quan:** CartPage, cart-context, header, các nút thêm nhanh; phối hợp CheckoutForm; trang wishlist và form newsletter/liên hệ.

| Mã | Ưu tiên | Nhiệm vụ | Kết quả và tiêu chí kiểm tra |
| --- | --- | --- | --- |
| M01 | P0 | Giỏ hàng trong HttpSession | Guest và khách đăng nhập dùng giỏ Session phía server, không tạo bảng cart trong MariaDB. Reload giữ giỏ khi phiên còn hạn; hai trình duyệt có giỏ độc lập. |
| M02 | P0 | Thêm sửa xóa mặt hàng | Dòng giỏ nhận diện bằng variantId; tăng số lượng đúng, đặt quantity nguyên dương và xóa dòng. Kiểm tra cartVersion để tránh hai tab ghi đè; API trả giỏ mới sau mutation. |
| M03 | P0 | Kiểm tra khả dụng trong giỏ | Đọc lại trạng thái sản phẩm/variant và tồn khi sửa giỏ. Hết hàng, ngừng bán hoặc đã xóa phải có thông báo rõ; client không được tự gửi giá/tổng có hiệu lực. |
| M04 | P0 | Tổng tiền và trải nghiệm checkout | Giỏ gọi pricing chung của Đức để hiển thị cùng subtotal/discount/ship/total với checkout. Đăng nhập giữ giỏ Guest; xử lý hết Session và lỗi mạng không báo đặt hàng thành công giả. |
| M05 | P1 | Mã khuyến mãi | Quản lý mã, mức giảm, thời hạn, đơn tối thiểu và hạn mức; áp dụng/bỏ mã trong Session. Chuyển mã sang checkout; hỗ trợ Đức kiểm tra redemption đồng thời khi tạo đơn. |
| M06 | P1 | Wishlist đồng bộ | Lưu danh sách cho khách đăng nhập, chống trùng user-product. Guest lưu tạm theo phiên rồi gộp khi login; nút tim ở card, chi tiết và header dùng cùng nguồn dữ liệu. |
| M07 | P1 | Newsletter và liên hệ | Form gửi API thật; email đăng ký không trùng, có xác nhận/hủy nhận tin bằng token. Yêu cầu liên hệ được lưu và có thông báo kết quả; phối hợp dịch vụ mail của Văn Nam. |
| M08 | P0 | Tích hợp và kiểm thử giỏ | Thay CartProvider bằng cart query/actions, đồng bộ count ở header và thêm nhanh. Test refresh, gộp dòng, cartVersion, thiếu tồn, coupon hết hạn và giỏ-checkout cùng tổng. |

**Bàn giao:** API giỏ/voucher/wishlist; mô hình giỏ Session; migration coupon/redemption và dữ liệu engagement; giao diện dùng cart server; test giỏ/voucher.

**Phối hợp:** Dùng variantId của Nguyên, kiểm tra tồn qua Thành và gọi pricing của Đức. Nhựt Nam quản lý nội dung giỏ và mã đã chọn; Đức kiểm tra lại voucher/hạn mức trong transaction tạo đơn.

## Nguyễn Vũ Thành 23667451

**Phạm vi:** Tồn kho thanh toán và thống kê. **Package dùng chung:** `presentation.controller; core.dto, core.entity, core.repository, core.service; infrastructure.mapper`.

**Giao diện liên quan:** DashboardPage, chỉ số tồn kho trong ProductsAdminPage, phần thanh toán đơn, xuất khách/đơn và PDF.

| Mã | Ưu tiên | Nhiệm vụ | Kết quả và tiêu chí kiểm tra |
| --- | --- | --- | --- |
| T01 | P0 | Tồn kho theo variant | Tồn riêng từng SKU, số nguyên không âm; service khởi tạo/điều chỉnh với reason/version. Stock tổng sản phẩm là số tổng hợp, không dùng làm giới hạn mọi màu-size. |
| T02 | P0 | Trừ hoàn tồn và xử lý đồng thời | Trong transaction của Đức, khóa variant theo thứ tự và kiểm tra lượng khả dụng. InventoryMovement/operation key chống hoàn hai lần; test hai khách mua đôi cuối chỉ một người thành công. |
| T03 | P0 | Thanh toán COD | Tách paymentMethod/paymentStatus khỏi orderStatus. Ghi nhận COD chưa thu tiền và xác nhận thu tiền theo quyền; tổng và phương thức hiển thị đúng trên đơn/phiếu PDF. |
| T04 | P1 | Chuyển khoản QR và đối soát | QR/hướng dẫn lấy số tiền, tài khoản nhận và mã tham chiếu từ server. Admin xác nhận theo giao dịch thực; khách bấm đã chuyển không tự PAID; xử lý timeout/đến muộn phối hợp Đức. |
| T05 | P1 | Hoàn tiền và lịch sử thanh toán | Đơn đã trả tiền bị hủy tạo REFUND_PENDING và ghi bằng chứng hoàn tiền. Chống xác nhận trùng/sai số tiền; chuyển khoản đến sau hủy được ghi nhận để xử lý, không tự hồi sinh đơn. |
| T06 | P1 | Dashboard và báo cáo | KPI, doanh thu ngày, top sản phẩm và đơn gần đây lấy từ MariaDB. Thống nhất doanh thu theo đơn hoàn thành/đã trả và hoàn tiền; lọc thời gian cùng múi giờ, không dùng số minh họa. |
| T07 | P1 | Xuất dữ liệu và PDF đơn hàng | CSV khách hàng/đơn theo bộ lọc và quyền; giữ tiếng Việt, xử lý CSV formula injection. PDF dùng snapshot và font Unicode, thể hiện là phiếu đơn hàng của website. |
| T08 | P0 | Tích hợp và kiểm thử kho thanh toán | Nối dashboard, payment, export và tồn vào API. Test trên MariaDB riêng: thiếu tồn, concurrent purchase, hủy lặp, payment/refund trùng, sai quyền và KPI không tính nhầm đơn hủy. |

**Bàn giao:** API/service tồn, payment và báo cáo; migration stock movement/payment/refund; thống kê MariaDB; export/PDF; test tranh chấp tồn và đối soát.

**Phối hợp:** Cung cấp service tồn cho Nguyên/Đức và kết quả thanh toán cho order. Thành ghi nhận tiền/hoàn tiền; Đức điều phối trạng thái đơn và hoàn tồn để tránh hai nơi cùng xử lý một lần hủy.

## Mốc triển khai và phụ thuộc

| Mốc | Nội dung | Phụ trách | Điều kiện kết thúc |
| --- | --- | --- | --- |
| G1 | Nền tảng và hợp đồng | Cả 5 thành viên | Chốt ERD, DTO/API, enum, policy phí/giảm giá, trừ/hoàn tồn; mỗi người viết migration phần mình. Backend kết nối DB test và lỗi API thống nhất. |
| G2 | Dữ liệu và luồng độc lập | Cả 5 thành viên | Tài khoản/phân quyền, catalog, giỏ, kho và COD chạy với API thật; mỗi phần có kiểm thử và màn hình được nối tương ứng. |
| G3 | Mua hàng hoàn chỉnh | Đức phụ trách luồng; cả nhóm phối hợp | Guest chọn giày, login giữ giỏ, checkout, tạo đơn, mail, xem đơn; Admin sửa quantity/trạng thái; kiểm tra rollback và concurrency. |
| G4 | Mở rộng và nghiệm thu | Cả 5 thành viên | Hoàn thiện P1, QR, voucher, wishlist, review, reset mật khẩu, report/export. Review chéo, chạy test, cập nhật báo cáo và chuẩn bị demo. |

## Hợp đồng phối hợp giữa các phần

| Dữ liệu hoặc luồng | Phối hợp | Nội dung cần thống nhất |
| --- | --- | --- |
| Biến thể | Nguyên -> Nhựt Nam, Đức, Thành | variantId/SKU/màu/size/trạng thái; tồn thay đổi qua inventory service của Thành. |
| Giỏ và báo giá | Nhựt Nam <-> Đức | Cart version và couponCode từ Session; pricing trả subtotal/discount/ship/total và quoteToken. |
| Đơn và tồn | Đức <-> Thành | Reserve/deduct/restore theo transaction và operation key; Đức là nơi điều phối tạo/sửa/hủy đơn. |
| Tài khoản và email | Văn Nam -> cả nhóm | Principal/quyền/CSRF/lỗi chuẩn; order ghi sự kiện outbox, mail worker gửi sau commit. |
| Thanh toán | Thành <-> Đức | Kết quả thanh toán có reference/amount/status; payment không tự sửa giỏ hoặc tự trừ/hoàn kho. |

## Quy tắc làm việc và nghiệm thu

- P0 là chức năng cốt lõi cần đạt trước; P1 là chức năng quan trọng để hoàn thiện giao diện đã có. Cả P0 và P1 đều thuộc kế hoạch phân công.
- Số đầu việc được chia bằng nhau, 8 nhóm mỗi người. Khi estimate hoặc kiểm thử cho thấy lệch khối lượng, nhóm điều chỉnh phần hỗ trợ nhưng giữ một người phụ trách chính cho mỗi chức năng.
- Mỗi người bàn giao cả backend, tích hợp React, migration/seed liên quan, test và mô tả kết quả; phần việc không kết thúc ở API riêng lẻ.
- Lớp Java đặt trong package tầng dùng chung dưới iuh.fit.soleva: core, infrastructure, presentation. Các thành viên phối hợp khi sửa lớp dùng chung; không tạo package cấp gốc riêng cho từng chức năng hay controller/service trùng nhau.
- Dùng chung một repository; nhánh theo chức năng, PR nhỏ. Người khác review trước khi merge. Không tự đổi DTO, enum hoặc tên cột chung mà chưa thống nhất.
- Kiểm tra chéo theo vòng: Đức -> Nguyên -> Nguyễn Văn Nam -> Ông Nhựt Nam -> Thành -> Đức. Mỗi người tự test trước; người review xác minh contract và trường hợp lỗi.
- Frontend tái dùng component hiện có, gọi API qua service/TanStack Query và VITE_API_URL; không fallback mock khi API lỗi.
- Kiểm thử tích hợp transaction/lock/unique trên MariaDB test độc lập. Không dùng dữ liệu thật để reset schema hoặc chạy seed phá dữ liệu.
- Các phần phụ thuộc dịch vụ ngoài được làm sau P0/P1 ổn định: OAuth do Văn Nam phụ trách; QR tự động do Thành phụ trách, phối hợp Đức; nội dung footer do Nguyên và newsletter do Ông Nhựt Nam hoàn thiện theo phạm vi đang có.

## Checklist bàn giao cho từng thành viên

- [ ] API và quy tắc nghiệp vụ hoạt động với dữ liệu MariaDB hoặc Session đúng phạm vi.
- [ ] Migration/seed, kiểu DTO và hướng dẫn cấu hình đã bàn giao.
- [ ] Giao diện tương ứng gọi API thật, có loading/empty/error/disabled.
- [ ] Test thành công, lỗi, phân quyền và trường hợp đồng thời liên quan đã chạy.
- [ ] PR được review chéo và đã tích hợp trên nhánh chung.
- [ ] Báo cáo và kịch bản demo phản ánh đúng kết quả thực hiện.
