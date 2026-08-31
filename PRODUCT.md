# Sản phẩm

<!-- impeccable:product-schema 1 -->

## Nền tảng

Web

## Công nghệ sử dụng

React, Vite, React Router, TypeScript, Tailwind CSS, các primitive của shadcn/ui, Lucide React, React Hook Form, Zod, TanStack Query và Spring Boot REST API.

## Người dùng

- Nhóm người dùng chính: khách hàng từ 16–35 tuổi, tìm kiếm và mua các sản phẩm giày dép hiện đại trên cả thiết bị di động và máy tính.

- Guest – Khách vãng lai: khám phá sản phẩm, tìm kiếm, lọc, so sánh các biến thể sản phẩm, quản lý giỏ hàng và đăng ký tài khoản.

- Customer – Khách hàng: thực hiện thanh toán/đặt hàng, quản lý thông tin cá nhân, xem lịch sử đơn hàng và theo dõi trạng thái đơn hàng.

- Admin – Quản trị viên: quản lý sản phẩm, danh mục, khách hàng, tồn kho và đơn hàng thông qua một khu vực quản trị riêng biệt.

## Mục đích sản phẩm

SOLEVA là một website thương mại điện tử giày dép dành cho thị trường Việt Nam.

Hệ thống cần giúp:

- Người dùng khám phá sản phẩm nhanh chóng.
- Việc lựa chọn biến thể sản phẩm như màu sắc và kích thước phải rõ ràng, không gây nhầm lẫn.
- Quá trình checkout và đặt hàng phải tạo cảm giác đáng tin cậy.
- Người dùng có thể dễ dàng quản lý và theo dõi đơn hàng sau khi mua.
- Admin có thể quản lý danh mục sản phẩm và xử lý đơn hàng hiệu quả.

Một trải nghiệm được xem là thành công khi khách hàng có thể đi từ bước khám phá sản phẩm đến khi tạo một đơn hàng hợp lệ mà không gặp sự nhầm lẫn, đồng thời Admin có thể quản lý danh mục và xử lý đơn hàng một cách nhanh chóng, hiệu quả.

## Định vị sản phẩm

SOLEVA kết hợp phong cách trình bày sneaker mang tính campaign/editorial với một quy trình mua hàng thực tế, ưu tiên người dùng Việt Nam.

Khu vực Admin có ngôn ngữ hình ảnh liên quan đến storefront nhưng phải được thiết kế thành một workspace vận hành riêng biệt, phục vụ hiệu quả công việc quản trị thay vì mang phong cách bán hàng.

## Bối cảnh sử dụng

Khách hàng thường:

- Duyệt sản phẩm bằng điện thoại.
- So sánh giữa các danh mục.
- So sánh giá sản phẩm.
- Lựa chọn màu sắc.
- Lựa chọn size giày theo hệ thống size Việt Nam/EU.
- Có thể rời khỏi website và quay lại sau để hoàn tất việc mua hàng.

Admin chủ yếu làm việc trên máy tính và cần:

- Bảng dữ liệu có mật độ thông tin cao.
- Bộ lọc rõ ràng.
- Ngôn ngữ trạng thái dễ hiểu.
- Các thao tác lặp lại phải nhanh chóng và thuận tiện.

## Khả năng và các ràng buộc

- Storefront bao gồm:
  - Trang chủ.
  - Danh sách sản phẩm.
  - Tìm kiếm.
  - Bộ lọc.
  - Sắp xếp.
  - Chi tiết sản phẩm.
  - Chức năng/điểm tương tác wishlist.
  - Giỏ hàng.
  - Checkout.
  - Xác thực người dùng.
  - Tài khoản cá nhân.
  - Quản lý và theo dõi đơn hàng.

- Admin bao gồm:
  - Dashboard.
  - Quản lý sản phẩm.
  - Quản lý danh mục.
  - Quản lý khách hàng.
  - Quản lý đơn hàng.
  - Các biểu mẫu nhập liệu.
  - Bộ lọc.
  - Cập nhật trạng thái đơn hàng.

- Trong phạm vi demo, có thể sử dụng mock data cục bộ có TypeScript type rõ ràng đối với những phần mà backend API chưa tồn tại.

- Việc truy cập API phải được tách riêng thông qua service layer.

- Không được hard-code URL production của backend trong component hoặc source code.

- Các kích thước responsive cần hỗ trợ:
  - 320px
  - 375px
  - 430px
  - 480px
  - 768px
  - 1024px
  - 1280px
  - 1440px trở lên

- Tất cả UI phải có các trạng thái phù hợp khi cần:
  - Loading.
  - Empty.
  - Error.
  - Disabled.
  - Unavailable.

- Vấn đề hiện chưa được quyết định:
  - Môi trường/đích triển khai production.
  - API contract thực tế của Spring Boot hiện chưa có trong workspace.

## Cam kết thương hiệu

- Tên thương hiệu đang sử dụng: **SOLEVA**.

- Giọng điệu:
  - Ngắn gọn.
  - Tự tin.
  - Hiện đại.
  - Sử dụng tiếng Việt tự nhiên.
  - Nội dung tập trung vào sản phẩm thay vì sử dụng các câu quảng cáo sáo rỗng.

- Tính cách thương hiệu:
  - Hiện đại.
  - Cao cấp.
  - Đô thị.
  - Lấy cảm hứng từ thể thao.
  - Tối giản.
  - Hướng đến thời trang.
  - Sạch sẽ và tinh gọn.

- Các thương hiệu tham khảo:
  - Nike.
  - Adidas.
  - New Balance.
  - JD Sports.
  - Foot Locker.
  - END Clothing.

Các thương hiệu trên chỉ được sử dụng làm chuẩn tham khảo về chất lượng thiết kế và trải nghiệm.

Không được sao chép:

- Nhận diện thương hiệu.
- Layout.
- Các yếu tố thiết kế đặc trưng.
- Nội dung độc quyền của các thương hiệu này.

- Bảng màu cơ sở bắt buộc:
  - Trắng.
  - Các bề mặt neutral/xám nhạt.
  - Màu gần đen cho text chính và hành động chính.
  - Các màu semantic được sử dụng có kiểm soát.
  - Một màu accent thương hiệu duy nhất, được sử dụng tiết chế.

## Dữ liệu và bằng chứng hiện có

- Người dùng đã cung cấp một master brief chi tiết bao gồm:
  - Các vai trò người dùng.
  - User flow.
  - Danh sách các trang.
  - Hành vi responsive.
  - Các trạng thái giao diện.
  - Accessibility.
  - Nội dung.
  - Các giới hạn về hình ảnh và thiết kế.
  - Technology stack.

- Hiện tại chưa có:
  - Logo chính thức.
  - Hình ảnh sản phẩm thực tế.
  - Đánh giá thực tế từ khách hàng.
  - Các tuyên bố về hiệu quả kinh doanh.
  - Nội dung pháp lý chính thức.
  - Tích hợp thanh toán thực tế.
  - Backend schema hoàn chỉnh.

Không được tự tạo các thông tin trên rồi thể hiện chúng như dữ liệu hoặc bằng chứng thực tế.

Nếu cần sử dụng trong bản demo, phải thể hiện rõ đó chỉ là dữ liệu minh họa.

## Nguyên tắc sản phẩm

1. **Sự rõ ràng của sản phẩm quan trọng hơn yếu tố trang trí.**

2. **Mobile phải là một trải nghiệm mua sắm được tái bố cục phù hợp, không phải phiên bản desktop bị thu nhỏ.**

3. **Biến thể sản phẩm, tồn kho, giá và trạng thái đơn hàng phải luôn được thể hiện rõ ràng.**

4. **Storefront và Admin có thể chia sẻ cùng design token và nhận diện thương hiệu, nhưng không được sử dụng cùng một kiểu layout.**

5. **Mọi interaction phải hỗ trợ keyboard và hoạt động ổn định trong các trạng thái loading, empty và error.**

## Khả năng tiếp cận và tính bao hàm

Mục tiêu đạt tiêu chuẩn **WCAG 2.1 AA**.

Giao diện phải hỗ trợ:

- Semantic HTML.
- Focus state dễ nhận biết.
- Keyboard navigation.
- Form label được liên kết đúng với input.
- Error message được liên kết với field tương ứng.
- Alt text có ý nghĩa cho hình ảnh.
- Độ tương phản màu sắc phù hợp.
- Hỗ trợ `prefers-reduced-motion`.
- Touch target tối thiểu khoảng 44px.
- Trạng thái không được truyền đạt chỉ bằng màu sắc.

## Các giả định

Các thông tin về sản phẩm và hệ thống trong tài liệu này được suy ra trực tiếp từ master brief mà người dùng đã cung cấp.

Hiện tại project chưa có:

- Implementation hoàn chỉnh.
- API contract chính thức.

Do đó:

- Demo data chỉ mang tính minh họa.
- Hình ảnh demo chỉ mang tính minh họa.
- Dữ liệu demo phải được tách biệt rõ ràng với dữ liệu production trong tương lai.
- Không được coi dữ liệu giả lập là dữ liệu thực tế của hệ thống.