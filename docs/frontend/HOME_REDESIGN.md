# SOLEVA — trang chủ Verdant và navbar kính mờ dùng chung

## Kết quả

- Giữ component `CinematicIntro`, hook `useHeroCarousel`, dữ liệu `heroSlides` và toàn bộ ảnh hero. Đã đối chiếu SHA-256 trước/sau, cả ba file giữ nguyên.
- Theo yêu cầu cập nhật của người dùng, navbar là một khối kính mờ liền mạch, nổi và bo góc trên toàn bộ route storefront. Tiếp tục dùng menu, tài khoản, giỏ hàng và số lượng sẵn có; admin giữ điều hướng riêng.
- Sáu phần mới sau hero: marquee/tuyên ngôn, bốn thẻ quỹ đạo, carousel sản phẩm, sáu bộ sưu tập kính mờ, FAQ và CTA/footer chuyển động.
- Nội dung tiếng Việt, giá/sản phẩm lấy từ `src/data/products.ts`, ảnh tái sử dụng từ `public/images`. Inter được lưu tại `public/fonts/soleva-verdant`.
- Hiệu ứng: chữ cuộn từng ký tự, xuất hiện khi cuộn, parallax, quỹ đạo xoay, ảnh giày nổi, hover, accordion và nền ảnh footer chuyển động. Hỗ trợ giảm chuyển động và bàn phím.
- React + Vite + TypeScript + Tailwind CSS hiện có; không thêm Next.js hay dependency.
- Các route mua sắm dùng navbar kính mờ chung, giữ nội dung và footer hiện có. Admin giữ hệ thống giao diện riêng. Hero gốc và sáu section sau hero tiếp tục giữ phạm vi đã chốt.

## File

`src/components/home/verdant/HomeMotion.tsx`: thành phần chuyển động dùng chung.

`src/components/home/verdant/SolevaSections.tsx`: nội dung, sản phẩm và các section.

`src/components/home/verdant/soleva-verdant.css`: token, hiệu ứng và các bản sửa footer/carousel, giới hạn trong trang chủ.

`src/components/store/header.tsx` và `store-header.css`: navbar kính mờ dùng chung cho toàn bộ storefront, điều hướng và trạng thái giỏ hàng.

`src/pages/HomePage.tsx`: ghép hero hiện tại với các section mới.

`src/App.tsx`: áp dụng shell trang chủ và chỉ dùng một footer.

`DESIGN.md` và `.impeccable/design.json`: ghi lại hai phạm vi rõ ràng: nội dung Verdant chỉ trong trang chủ; navbar kính mờ dùng trên mọi route storefront, không áp dụng sang admin.

## Chạy

```powershell
cd D:\www\baitaplonwww\frontend
npm run dev
```

Trang đang chạy tại `http://localhost:5173/`.

```powershell
npm run build
```

Lệnh build chạy TypeScript trước khi tạo bản production. Đã chạy thành công sau thay đổi cuối.

## Sửa theo phản hồi hiện tại

- Navbar trắng xám, chữ/nút đen trắng; căn giữa tối đa 1280px, cách đỉnh 12px, cao 56px, bo 30px. Blur 24px với saturation 0%. Dưới 900px cao 52px, bo 28px; trang ngoài home chừa đầu 84px/80px.
- Carousel bị giãn ở màn hình (2560px) do margin phải âm. Rail hiện nằm trong (100%) container tối đa (1200px), không có margin âm; bốn card trên desktop, hai trên tablet và một card kèm phần nhìn trước trên mobile. Nút điều hướng dùng chiều rộng card và gap đo thực tế; `ResizeObserver` và sự kiện scroll cập nhật trạng thái disabled ở hai đầu.
- Chữ footer bị cắt vì khung ký tự thấp hơn glyph. Khung và glyph hiện cùng line-height (1.45), giữ hiệu ứng cuộn chữ và quy tắc focus khi giảm chuyển động.
- Footer kính là panel căn giữa, tối đa (1280px), bo cả bốn góc (32px)/(28px), nền trắng (16%), blur (28px), padding ngang desktop (40px), mobile (24px). Ảnh và chuyển động nền giữ nguyên.

## Kiểm tra

- Build và TypeScript hiện tại đã chạy thành công theo bản ghi bàn giao của đợt sửa này.
- Bằng chứng hiện tại nằm tại `D:/demo-ui/soleva-fixes/review`: `desktop.png` (1440px), `mobile.png` (390px), `wide-products.png` và `wide-footer.png` (2560px), cùng các crop `wide-footer-panel.png`, `mobile-hero.png`, `mobile-products.png`, `mobile-footer.png`.
- `brief.md` và `finish-review.md` trong thư mục bằng chứng ghi phạm vi và đánh giá đợt sửa hiện tại. Các ảnh và kết luận chốt của đợt `soleva-redesign` trước được thay thế bởi bằng chứng mới cho navbar, footer và carousel.
- Hero source, hook và dữ liệu không đổi trong đợt sửa này. Các ghi nhận kiểm tra hero trước đó vẫn là lịch sử của phần được giữ lại, không thay thế việc kiểm tra bản sửa mới.
- Mechanical detector đã chạy một lần cho đợt sửa và đưa ra advisory về token của tài liệu cũ. Tài liệu đã được cập nhật từ source thực tế; không khẳng định đã chạy lại detector hoặc kết quả không còn advisory.

## Cập nhật carousel sản phẩm

Bốn sản phẩm hiển thị cùng lúc trên desktop. Rail tự trượt chậm 22px/s, đảo chiều tại hai đầu, có nút tạm dừng/tiếp tục. Rê chuột hoặc focus dừng chuyển động; mobile vẫn vuốt ngang. Tắt tự chạy khi ở ngoài màn hình, tab ẩn hoặc bật giảm chuyển động.
