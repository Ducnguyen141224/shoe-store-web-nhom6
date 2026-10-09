# Hero SOLEVA theo chuyển động Nova

Tham khảo chuyển động: https://nova-template.modulify.website/

## Cấu trúc

- `src/components/home/CinematicIntro.tsx`: giao diện, nút điều khiển và thao tác vuốt.
- `src/hooks/useHeroCarousel.ts`: chuyển cảnh GSAP, tự chạy, hàng đợi thao tác và quản lý vòng đời.
- `src/data/hero-slides.ts`: ảnh, nội dung, điểm cắt ảnh và đường dẫn bộ sưu tập.
- `src/index.css`: các lớp `showcase-*` dành riêng cho hero.
- `public/images/home/hero/`: ảnh WebP dùng trực tiếp trong dự án.

Hero phủ toàn bộ chiều rộng và phần chiều cao màn hình bên dưới header. Mỗi slide giữ khoảng 4,8 giây. Khung ảnh mở rộng trong 1,35 giây, tiêu đề hiện lần lượt từng dòng và hoàn tất sau khoảng 1,47 giây. Bộ đếm và dãy ảnh cập nhật cùng slide. Có thể chọn ảnh, dùng nút trước/sau, phím mũi tên hoặc vuốt ngang trên điện thoại.

Tự chạy tạm dừng khi trỏ chuột vào dãy ảnh/nút điều khiển, khi điều khiển đang có tiêu điểm bàn phím, khi hero ra khỏi màn hình hoặc khi tab bị ẩn. Nút tiếp tục cho phép chủ động chạy lại. Với cài đặt giảm chuyển động, trình chiếu chỉ đổi ảnh khi người dùng thao tác.

Card bo góc 20px như Nova, kể cả lúc bắt đầu mở rộng thành ảnh nền. Khi tải trang hoặc F5, ảnh nền thu phóng nhẹ, tiêu đề mở từng dòng và dãy card trượt vào lần lượt trong khoảng 1,55 giây. Tự chạy chỉ bắt đầu sau hiệu ứng này; thao tác chọn slide trong lúc mở đầu được giữ trong hàng đợi. Hiệu ứng mở đầu được bỏ qua khi bật giảm chuyển động và không cần thêm thư viện hay ảnh mới.

## Bộ ảnh

Hai bộ ảnh `court` và `campaign` được tái sử dụng từ dự án. Ba bộ ảnh `city`, `studio`, `track` được tạo bằng công cụ imagegen tích hợp, sau đó xuất bản desktop, mobile và ảnh xem trước WebP. Các ảnh mới là ảnh chiến dịch minh họa, không ánh xạ đến một mẫu sản phẩm cụ thể trong dữ liệu.

| Bộ ảnh mới | Ảnh desktop | Ảnh mobile |
| --- | --- | --- |
| City | `public/images/home/hero/soleva-city-desktop.webp` | `public/images/home/hero/soleva-city-mobile.webp` |
| Studio | `public/images/home/hero/soleva-studio-desktop.webp` | `public/images/home/hero/soleva-studio-mobile.webp` |
| Track | `public/images/home/hero/soleva-track-desktop.webp` | `public/images/home/hero/soleva-track-mobile.webp` |

Ảnh nền hiện tại và ảnh nền kế tiếp được ưu tiên tải. Dãy ảnh dùng các tệp xem trước riêng có hậu tố `-preview.webp` và `-preview-mobile.webp`.

## Prompt tạo ảnh

Các prompt gốc dưới đây được giữ nguyên để có thể tái tạo hoặc phát triển bộ ảnh.

### City

Create a photorealistic premium footwear campaign photograph for SOLEVA ecommerce hero. Wide landscape 16:9, no text, no logos, no watermarks. A beautifully detailed off-white leather low-top sneaker with forest-green heel detail, worn with white socks and charcoal straight trousers, sharply in focus at center-right on a light gray concrete city staircase. Cropped waist-down, no face. Architectural urban editorial, daylight, pale green trees and modern stone in background, quiet darker negative space on left for white title overlay. Real materials, convincing anatomy and sole, sophisticated shoe photography. Sneaker must remain in center 40-65% of frame so a portrait center crop works.

### Studio

Create a photorealistic premium footwear campaign photograph for SOLEVA ecommerce hero. Wide landscape 16:9, no words or logos or watermarks. One exquisite white and blush-pink retro sneaker with pale mint panel accents, intact realistic rubber outsole and crisp stitching, artfully resting sideways on a pale mint sculptural stone plinth, soft bright white studio architectural background with subtle daylight shadows and a peach wall in far right. Shoe clearly visible, complete, large but not oversized, centered near 58% horizontal and 54% vertical so portrait crop works. Premium fashion editorial still-life, real leather and mesh textures, calm airy photography with negative space on left for UI text.

### Track

Create a photorealistic high-end sport footwear campaign photograph for SOLEVA ecommerce hero. Wide landscape 16:9, no words or logos or watermarks. A pair of sharply detailed electric-lime and white technical running sneakers worn by a runner on a terracotta red athletics track, strong low-angle composition, only lower legs visible, real mesh material and realistic high-performance midsoles. Main nearest shoe fully visible in the center 50-65% horizontal, low sun side lighting, out-of-focus stadium architecture, warm clean editorial photography, convincing natural anatomy. Left third has quieter darker red track negative space for white web title. Large shoe subject survives portrait crop, no extreme fisheye.
