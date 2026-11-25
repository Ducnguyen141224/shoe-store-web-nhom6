BỘ DỮ LIỆU 200 MẪU GIÀY/DÉP THẬT – SOLEVA
Nguồn chính thức: https://bitis.com.vn
Ngày thu thập: 25/11/2026. Thời điểm chi tiết và URL từng màu nằm trong catalog.json.

THÀNH PHẦN
- 200 mã mẫu khác nhau, gộp các màu của cùng mã mẫu vào một sản phẩm.
- 393 ảnh màu riêng, 2.261 biến thể màu–size; không tự thêm size ngoài nguồn.
- Các nhãn size số của nguồn được lưu vào hệ size EU đang có của dự án.
- Giá VND là giá nguồn tại lúc thu thập, không phải giá bảo đảm ở thời điểm sau.
- Tên màu giữ theo nguồn. Mã hex chỉ là màu đại diện cho chấm chọn màu trên UI,
  không phải thông số đo màu do nhà sản xuất công bố; ảnh là căn cứ đối chiếu màu.
- Chất liệu được rút từ thông tin nguồn; trường chưa xác nhận được để trống.
- 3 mã mẫu dùng ảnh trùng với mẫu khác đã bị loại; một trang đăng lại SKU dưới tên
  màu khác cũng đã được gộp, không thêm bản trùng vào database.
- Ảnh thuộc nguồn Biti's. Giữ thông tin nguồn khi sử dụng cho bài tập.

CÁCH NHẬP TRÊN MÁY CỦA BẠN
1. Giải nén toàn bộ gói, giữ thư mục media bên cạnh các file SQL.
2. Cập nhật backend có hỗ trợ ảnh theo danh mục trước khi cài đặt ảnh.
   Mở PowerShell tại thư mục gói và chạy (cần Node.js):
   .\install-images.ps1 -ProjectRoot 'D:\Video OBS\shoe-store-web-nhom6'
   Ảnh được lưu một bản trong backend/uploads/catalog/theo-danh-muc, tên có
   tên sản phẩm không dấu và màu. File .catalog-200-images.properties liên kết mã
   UUID trong database đến đúng ảnh; phải giữ file này cùng thư mục ảnh.
3. Khi chạy backend trong IntelliJ, đặt Working directory là thư mục backend.
   Nếu bạn đã đặt app.catalog.storage-root riêng, thêm -StorageRoot 'duong-dan-do'
   khi chạy install-images.ps1 để cài ảnh và file liên kết đúng thư mục.
   Tên thư mục mặc định được backend dùng là ./uploads/catalog.
4. Trong HeidiSQL, chọn database soleva hiện tại. Chạy TOÀN BỘ file:
   01_import_catalog.sql
   File này chỉ thêm danh mục/màu/size/sản phẩm/ảnh/biến thể cần thiết; không xóa
   đơn hàng cũ. Có thể chạy lại mà không nhân đôi dữ liệu của gói.
   Cần schema hiện tại của dự án, gồm catalog_revision, stock_initialized,
   inventory_movements và assistant_catalog_sync_jobs.
5. TỒN KHO: sau bước 4, số lượng LOCAL là 0 và chưa khởi tạo kho.
   Đây là lựa chọn chủ động vì tồn kho của cửa hàng bạn không có dữ liệu thực tế.
   - Nếu nhập kho thật: dùng chức năng kho của dự án để nhập số lượng bạn có.
   - Nếu cần test AI/giỏ hàng/đặt hàng: tùy chọn chạy 02_demo_stock.sql.
     Nó khởi tạo 5 đôi/biến thể từng được nguồn báo còn hàng ở thời điểm chụp.
     ĐÂY LÀ TỒN KHO TEST, KHÔNG PHẢI TỒN KHO THẬT CỦA BITI'S HAY CỬA HÀNG BẠN.
     Chạy lại không cấp thêm hàng và không ghi đè số lượng đã thay đổi sau đó.
6. Nếu muốn bỏ các mẫu cũ đang dùng 4 hình giày minh họa, tùy chọn chạy:
   03_hide_old_placeholder_products.sql
   Chỉ chuyển sản phẩm placeholder cũ sang INACTIVE, không xóa đơn/biến thể/tồn kho.
   Sản phẩm cũ đã được thay ảnh FILE sẽ không bị script này ẩn.
7. Chạy 04_verify.sql để đối chiếu số lượng. Tải lại frontend; chạy lại backend
   nếu bạn vừa thay Working directory/cấu hình đường dẫn ảnh.

KIỂM TRA TRÊN GIAO DIỆN
- Chọn một mẫu có nhiều màu, lần lượt bấm từng màu; ảnh và tên màu phải khớp.
- Trong trang chi tiết, size nào được chọn phải thuộc đúng màu hiện tại.
- Trước khi khởi tạo tồn kho, chưa thêm vào giỏ/đặt hàng được là đúng.
- AI lấy catalog mới qua hàng đợi assistant_catalog_sync_jobs. Phải bật cấu hình
  vector/embedding đang dùng và chờ đồng bộ; nếu đồng bộ bị tắt, dữ liệu vẫn có
  trong trang sản phẩm nhưng AI chưa tìm thấy ngay.
- catalog.json và products.csv có URL nguồn, mã SKU hãng và ảnh theo từng màu.

TÁI TẠO ẢNH SAU KHI LẤY CODE TỪ GIT
Tại thư mục dự án chạy:
node backend/scripts/build-real-catalog.mjs --materialize
Ảnh tải về output/catalog-200/media, kiểm tra SHA-256 theo catalog.json.
Sau đó chạy install-images.ps1 như bước 2; không copy ảnh UUID vào catalog.

CHUYỂN ẢNH ĐANG CÓ SANG DANH MỤC, CHỈ GIỮ MỘT BẢN
Sau khi cập nhật backend, tại thư mục dự án chạy:
node backend/scripts/organize-catalog-images.mjs
Nếu bạn dùng thư mục ảnh riêng, truyền đường dẫn đó làm tham số:
node backend/scripts/organize-catalog-images.mjs 'D:/duong-dan/catalog'
Script tạo thư mục theo-danh-muc ngay bên trong thư mục ảnh:
- giay-the-thao/giay-the-thao-nu-bitis-hunter-aura-2-0_nau.jpg
- dep-thong-dung/dep-nu-bitis-ben-thanh_kem.jpg
- Tên sản phẩm và màu viết thường, không dấu, nối các từ bằng dấu gạch ngang.
- Bỏ mã mẫu khỏi tên file; nếu tên sản phẩm trùng trong danh mục thì thêm -2,
  -3... để phân biệt. Mã mẫu vẫn có trong danh-sach-anh.csv để tra cứu.
- danh-sach-anh.csv: đối chiếu danh mục, sản phẩm, màu, tên file và mã database.
Backend lấy trực tiếp ảnh trong danh mục. Script kiểm tra hash tất cả ảnh,
ghi file liên kết rồi xóa các bản UUID và các tên file mã mẫu cũ tương ứng.
Đường dẫn ảnh trên web và dữ liệu đơn hàng vẫn giữ nguyên; không nhập lại SQL.
Chạy lại script không nhân đôi ảnh, không ghi đè ảnh khác nội dung catalog.
Khởi động lại backend sau khi cập nhật mã Java.

KIỂM THỬ ĐÃ THỰC HIỆN
- Nhập SQL 2 lần trong database thử nghiệm riêng: vẫn đúng 200 sản phẩm.
- Kiểm tra SKU và tổ hợp màu–size không trùng; mỗi màu đều có ảnh tương ứng.
- 393 ảnh có hash khác nhau, kiểm tra file/hash và liên kết image_id từ nguồn.
- Khởi tạo tồn kho test 2 lần không tăng tồn lặp; không reset tồn sau điều chỉnh.
- Tổng biến động kho khớp số lượng hiện tại. Chi tiết trong verification.json.
- Chưa nhập bộ dữ liệu này vào database soleva của bạn.
