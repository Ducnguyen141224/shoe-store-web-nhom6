# Hệ Thống Thiết Kế SOLEVA

## Định hướng

SOLEVA sử dụng phong cách hình ảnh kết hợp giữa “phòng thí nghiệm giày dép” và “lookbook đô thị”.

Phần storefront cần tạo cảm giác như một đội ngũ sản phẩm đang giới thiệu một mẫu giày mới trong không gian phòng thí nghiệm vật liệu sạch sẽ, sau đó mở rộng sang phong cách chiến dịch thời trang đường phố mang tính biên tập.

Khu vực quản trị vẫn giữ cùng tinh thần chính xác này thông qua nhãn danh mục rõ ràng, bảng dữ liệu có mật độ thông tin cao và các điểm nhấn trạng thái màu cobalt được sử dụng có kiểm soát.

## Thông số thiết kế

- Storefront: độ biến thiên 7, chuyển động 4, mật độ 5.
- Admin: độ biến thiên 4, chuyển động 2, mật độ 8.
- Chủ đề: ưu tiên giao diện sáng, phù hợp với bảng màu trắng và xám nhạt đã được xác định trong định hướng thương hiệu.

## Màu sắc

- `lab-white`: `#FFFFFF`
- `lab-surface`: `#F4F5F7`
- `lab-elevated`: `#FAFAFB`
- `carbon`: `#101114`
- `graphite`: `#5B606A`
- `muted`: `#7C828D`
- `rule`: `#DDE0E5`
- `cobalt`: `#1746E0`
- `cobalt-hover`: `#1138B9`

Màu trạng thái:

- Thành công: `#18794E`
- Cảnh báo: `#A15C00`
- Nguy hiểm: `#C7353A`
- Thông tin: `#1746E0`

Màu cobalt chỉ được sử dụng cho:

- Hành động chính
- Trạng thái được chọn
- Focus
- Một điểm nhấn trong campaign

Không sử dụng cobalt như một màu trang trí cho toàn bộ section.

## Typography

- Font chính cho Display và UI: Manrope Variable, tải thông qua `@fontsource-variable/manrope`.
- Số liệu và ký hiệu kỹ thuật sử dụng cùng font, kết hợp với tabular numerals và nhãn viết hoa khi cần.
- Storefront display: độ đậm 700–800, line-height gọn, tối đa 64px trên desktop.
- Admin: font cơ sở 14px, ưu tiên phân cấp bằng độ đậm và sắc độ thay vì tăng kích thước chữ.
- Letter spacing giữ ở mức 0, ngoại trừ các nhãn kỹ thuật ngắn có thể sử dụng `0.08em`.

## Bố cục

- Chiều rộng tối đa của storefront: 1440px.
- Khoảng cách nội dung với mép:
  - Mobile: 20px
  - Tablet: 32px
  - Desktop: 48px
- Hero storefront: bố cục chia bất đối xứng trong một mặt phẳng hình ảnh liên tục.
- Product grid:
  - Mobile: 2 cột
  - Tablet: 3 cột
  - Desktop: 4 cột
- Admin:
  - Sidebar desktop: 248px
  - Mobile: chuyển thành drawer gọn
- Hệ thống spacing sử dụng các giá trị:
  `4, 8, 12, 16, 20, 24, 32, 40, 48, 64, 80, 96`.

## Hình dạng và độ sâu

- Input: border-radius 8px.
- Button: border-radius 8px.
- Product media và card: border-radius 10px.
- Dialog và sheet: border-radius 16px.
- Card storefront sử dụng bề mặt phẳng và ranh giới hình ảnh rõ ràng, không dùng shadow.
- Admin sử dụng border nhẹ và chỉ một mức elevation thấp cho menu hoặc dialog.

## Đặc trưng nhận diện

Measurement rail là yếu tố nhận diện đặc trưng của SOLEVA.

Nó xuất hiện dưới dạng ký hiệu đo lường hoặc chú thích kỹ thuật hữu ích tại:

- Hero
- Product gallery
- Size selector
- Một số khu vực tồn kho được chọn trong Admin

Measurement rail không được biến thành lưới trang trí phủ toàn bộ trang.

## Chuyển động

- Thời gian transition: 160–260ms.
- Easing sử dụng:
  `cubic-bezier(0.23, 1, 0.32, 1)`.
- Product media có hiệu ứng zoom nhẹ khi hover bằng con trỏ.
- Drawer, sheet và toast dùng motion để truyền đạt thay đổi trạng thái.
- Không sử dụng scroll hijacking.
- Không sử dụng animation lặp vô hạn mang tính trang trí.
- Khi người dùng bật reduced motion, loại bỏ translate và scale nhưng vẫn giữ phản hồi trạng thái tức thời.

## Quy tắc component

- Ưu tiên native controls.
- Sử dụng accessible headless primitives cho:
  - Dialog
  - Select
  - Menu
- Mọi icon-only button phải có accessible name.
- Nếu icon khó hiểu, cần có tooltip.
- Product card phải ưu tiên hình ảnh sản phẩm và chỉ hiển thị tối đa một secondary action.
- Form luôn phải có label.
- Error message phải xuất hiện ngay cạnh hoặc ngay dưới field bị lỗi.
- Status luôn phải kết hợp text với màu sắc.
- Loading state sử dụng skeleton phù hợp với layout thật.
- Empty state và error state phải cung cấp hành động để người dùng tiếp tục hoặc phục hồi.

## Tài nguyên

- Homepage comp:
  `frontend/public/design/soleva-home-comp.png`

- Hero photography:
  `frontend/public/images/hero-lab-sneaker.png`

- Product sheet:
  `frontend/public/images/product-sheet.png`

  Sử dụng bằng cách crop theo từng quadrant.

- Category sheet:
  `frontend/public/images/category-sheet.png`

  Sử dụng bằng cách crop theo từng quadrant.

Tất cả hình ảnh được tạo ra chỉ mang tính minh họa và không chứa tuyên bố thương mại thực tế về sản phẩm.
