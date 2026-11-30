# Dựng SOLEVA trên máy mới

**Cập nhật:** database MariaDB mới dùng lần lượt 2 file hợp nhất: [01_soleva_schema.sql](../backend/database/01_soleva_schema.sql) (tạo database và 41 bảng) và [02_soleva_data.sql](../backend/database/02_soleva_data.sql) (chèn dữ liệu khởi tạo và dữ liệu cửa hàng mẫu). Xem [hướng dẫn backend](../backend/README.md) và [cấu hình QR](backend/PAYMENT_SETUP.md) trước các bước chạy local bên dưới.

Hướng dẫn này dành cho môi trường local trên Windows với PowerShell. Repository có hai ứng dụng: Spring Boot trong `backend/` và React/Vite trong `frontend/`. Mỗi thành viên dùng database và các khóa riêng trên máy mình; không gửi mật khẩu, App Password hay OAuth Client Secret qua Git/chat.

## 1. Công cụ cần có

- Git và MariaDB 10.6 trở lên. HeidiSQL có thể dùng để import SQL và tạo tài khoản database.
- JDK 21. Dùng Maven Wrapper trong `backend/` hoặc Maven 3.6.3 trở lên; kiểm tra bằng `java -version` và `.\backend\mvnw.cmd -version`.
- Node.js phù hợp với Vite trong `frontend/package-lock.json`: Node 20.19 trở lên hoặc 22.12 trở lên; kiểm tra bằng `node --version`.

```powershell
git clone https://github.com/Ducnguyen141224/shoe-store-web-nhom6.git
Set-Location .\shoe-store-web-nhom6
```

Nếu `mvn` không được nhận diện, dùng `.\mvnw.cmd` trong `backend/` thay cho `mvn`; Maven Wrapper đã có trong repository. Với file cấu hình local, chạy `.\mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=local'` hoặc chọn Active profiles = local trong IntelliJ.

## 2. Database MariaDB

**Máy đã có dữ liệu:** giữ database hiện tại. Nếu thiếu bảng khuyến mãi thì chạy V9; chạy thêm [V12__account_carts.sql](../backend/src/main/resources/db/migration/V12__account_carts.sql) để bổ sung lưu giỏ theo tài khoản. Không nhập lại schema hoặc dữ liệu mẫu cho việc cập nhật này. Đăng nhập gộp giỏ Guest vào giỏ tài khoản: cùng màu/size cộng số lượng, biến thể khác được giữ lại, đăng nhập lại không cộng lặp. Nếu vượt tồn hoặc giới hạn giỏ thì cần điều chỉnh trước khi thanh toán. Guest và báo giá thanh toán vẫn nằm trong Session.

**Máy mới, database trống:** đăng nhập MariaDB bằng tài khoản có quyền tạo database, mở và chạy **một lần** `backend/database/01_soleva_schema.sql` trong HeidiSQL (hoặc CLI `mariadb`) để tạo database `soleva` cùng toàn bộ 41 bảng (gồm `registration_challenges`, các bảng đơn hàng, kho, thanh toán và Sole AI). Sau đó chạy tiếp `backend/database/02_soleva_data.sql` để nạp vai trò, 18 tài khoản mẫu (mật khẩu `Soleva@123`), 60 đơn hàng, 32 sản phẩm nền và toàn bộ 200 mẫu Biti's (393 ảnh màu, 2.261 biến thể, tồn kho demo). Không import lại file schema vào database đã có dữ liệu.

Tải và sắp xếp 393 file ảnh thật của bộ 200 mẫu Biti's về `backend/uploads/catalog/theo-danh-muc/` (từ thư mục gốc repository):

```powershell
node backend/scripts/build-real-catalog.mjs --materialize
.\output\catalog-200\install-images.ps1 -ProjectRoot .
```

Kiểm tra sau khi import:

```sql
SELECT COUNT(*) AS role_count FROM soleva.roles;
SELECT COUNT(*) AS product_count FROM soleva.products;
SELECT COUNT(*) AS variant_count FROM soleva.product_variants;
SHOW TABLES FROM soleva LIKE 'registration_challenges';
```

Với bộ dữ liệu đầy đủ, ba số đếm lần lượt là `2`, `232` (32 sản phẩm nền + 200 mẫu Biti's), `2801`.

Để thử trên máy cá nhân, có thể dùng tài khoản MariaDB `root` đã dùng trong HeidiSQL; **không cần tạo thêm user**. Nếu muốn dùng tài khoản ứng dụng riêng với quyền giới hạn, tạo bằng kết nối quản trị của HeidiSQL. Ví dụ SQL dưới đây dùng mật khẩu **do từng thành viên tự chọn**, chỉ chạy trên database local; không lưu lệnh chứa mật khẩu thật vào repository:

```sql
CREATE USER 'soleva'@'localhost' IDENTIFIED BY 'THAY_BANG_MAT_KHAU_LOCAL';
GRANT SELECT, INSERT, UPDATE, DELETE ON soleva.* TO 'soleva'@'localhost';
```

Nếu tài khoản `soleva` đã tồn tại thì không chạy lại `CREATE USER`; dùng mật khẩu hiện có và kiểm tra quyền. Backend dùng `ddl-auto=validate`, không tự tạo/sửa bảng. Flyway đang tắt.

## 3. PowerShell thứ nhất: cấu hình database cho backend

Mở PowerShell tại **thư mục gốc repository**. Nếu thử local bằng `root`, chạy đúng các lệnh sau. Mật khẩu được nhập vào ô ẩn và chỉ tồn tại trong cửa sổ PowerShell này:

```powershell
Set-Location .\backend
$env:DB_USERNAME = 'root'
$dbSecure = Read-Host 'Mật khẩu MariaDB root' -AsSecureString
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $dbSecure).Password
Remove-Variable dbSecure
```

Nếu dùng user riêng đã tạo ở bước 2, thay `root` bằng `soleva` và nhập mật khẩu của user đó. `root` chỉ dành cho thử local; không dùng cho môi trường chia sẻ/deploy. Nếu MariaDB không ở `localhost:3306/soleva`, đặt thêm `$env:DB_URL` bằng JDBC URL đầy đủ trong cùng PowerShell. Lệnh backend mặc định kết nối đến `jdbc:mariadb://localhost:3306/soleva`.

## 4. Cấu hình Gmail để thử OTP và email mật khẩu

Thực hiện **trong PowerShell thứ nhất, trước khi chạy backend**. Gmail gửi thư cần bật xác minh hai bước và tạo **App Password**; đây là mã riêng cho ứng dụng, không phải mật khẩu đăng nhập Gmail. Thay hai địa chỉ mẫu bằng Gmail gửi thư của mình và nhập App Password qua ô ẩn:

```powershell
$env:MAIL_ENABLED = 'true'
$env:SMTP_HOST = 'smtp.gmail.com'
$env:SMTP_PORT = '587'
$env:SMTP_AUTH = 'true'
$env:SMTP_STARTTLS = 'true'
$env:SMTP_USERNAME = 'gmail-gui-thu@gmail.com'
$env:SMTP_FROM = 'gmail-gui-thu@gmail.com'
$smtpSecure = Read-Host 'Gmail App Password' -AsSecureString
$env:SMTP_PASSWORD = [System.Net.NetworkCredential]::new('', $smtpSecure).Password
Remove-Variable smtpSecure
$env:APP_FRONTEND_URL = 'http://localhost:5173'
```

Chạy tiếp đoạn sau trong **cùng PowerShell**. Lần đầu nó tạo khóa mã hóa email và lưu bằng DPAPI ngoài repository; những lần sau nó nạp lại khóa. Giữ nguyên khóa khi database vẫn còn email bảo mật đang chờ gửi:

```powershell
$keyFile = Join-Path $env:APPDATA 'SOLEVA\mail-token-key.dpapi'
if (Test-Path -LiteralPath $keyFile) {
    $secureKey = Get-Content -LiteralPath $keyFile | ConvertTo-SecureString
    $env:MAIL_TOKEN_KEY = [System.Net.NetworkCredential]::new('', $secureKey).Password
    Remove-Variable secureKey
} else {
    $keyBytes = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($keyBytes) } finally { $rng.Dispose() }
    $env:MAIL_TOKEN_KEY = [Convert]::ToBase64String($keyBytes)
    New-Item -ItemType Directory -Path (Split-Path -Parent $keyFile) -Force | Out-Null
    ConvertTo-SecureString -String $env:MAIL_TOKEN_KEY -AsPlainText -Force |
        ConvertFrom-SecureString | Set-Content -LiteralPath $keyFile
}
```

Nếu chỉ cần mở web và xem dữ liệu mẫu, có thể bỏ qua bước 4. Khi đó đăng ký OTP, đặt lại/tạo mật khẩu qua email sẽ trả lỗi do chưa có SMTP.

## 5. Cấu hình Google nếu muốn thử đăng nhập Google

Tạo OAuth Client ID loại **Web application** trong Google Auth Platform. Redirect URI phải là `http://localhost:8080/login/oauth2/code/google`. Nếu ứng dụng còn ở chế độ Testing, thêm Gmail thử nghiệm vào danh sách test users. Sau đó chạy trong **PowerShell thứ nhất, trước khi chạy backend**:

```powershell
$env:OAUTH_PUBLIC_URL = 'http://localhost:8080'
$env:GOOGLE_CLIENT_ID = 'THAY_BANG_GOOGLE_CLIENT_ID'
$googleSecure = Read-Host 'Google Client Secret' -AsSecureString
$env:GOOGLE_CLIENT_SECRET = [System.Net.NetworkCredential]::new('', $googleSecure).Password
Remove-Variable googleSecure
$env:OAUTH_ENABLED = 'true'
```

Nếu bỏ qua bước 5, backend vẫn chạy nhưng nút Google không khả dụng. Facebook không được hỗ trợ. Không đưa Client Secret lên Git hoặc chat.

## 6. Chạy backend

Trong **PowerShell thứ nhất** (đang ở `backend/` và đã đặt các biến cần thiết), chạy:

```powershell
mvn verify
mvn spring-boot:run
```

`mvn verify` là bước kiểm tra code, có thể bỏ qua nếu chỉ muốn mở web. Đợi log có `Started SolevaApplication`, rồi mở `http://localhost:8080/actuator/health`; thành phần `db` cần có trạng thái `UP`. Nếu PowerShell báo `mvn` không được nhận diện, cài Maven và thêm thư mục `bin` vào `PATH`, hoặc gọi `mvn.cmd` bằng đường dẫn cài Maven trên máy đó. Nếu backend báo lỗi kết nối/Hibernate Dialect, kiểm tra service MariaDB, URL, username và mật khẩu.

## 7. PowerShell thứ hai: chạy frontend

Mở **PowerShell mới tại thư mục gốc repository**, sau đó chạy:

```powershell
Set-Location .\frontend
if (-not (Test-Path .env.local)) { Copy-Item .env.example .env.local }
npm ci
npm run dev
```

Mở URL Vite in ra terminal, mặc định `http://localhost:5173`. File `.env.example` đặt `VITE_API_URL=/api/v1` và chuyển tiếp API đến `http://localhost:8080`; không cần sửa nếu chạy hai cổng mặc định. `frontend/.env.local` là file cấu hình riêng của máy và đã được `.gitignore` loại khỏi Git.

## 8. Thử chức năng

1. Mở `http://localhost:8080/actuator/health`: `db` phải là `UP`.
2. Mở `http://localhost:5173`, đăng ký bằng email mới, nhận và nhập OTP. Bước này cần cấu hình Gmail ở bước 4.
3. Đăng nhập bằng email/mật khẩu, xem và sửa hồ sơ, đổi mật khẩu; đăng nhập lại bằng mật khẩu mới.
4. Nếu bật Google ở bước 5, đăng nhập bằng email Google mới. Tài khoản chưa có mật khẩu SOLEVA sẽ thấy **Tài khoản → Tạo mật khẩu**; gửi liên kết qua email rồi thử đăng nhập bằng cả hai cách. Tạo mật khẩu qua email cũng cần bước 4.
5. Nếu muốn kiểm tra code, chạy `mvn verify` trong `backend/`, `npm run lint` và `npm run build` trong `frontend/`.

Nếu đóng PowerShell thứ nhất, các biến môi trường trong cửa sổ đó sẽ mất. Lần chạy sau đặt lại mật khẩu DB, App Password, Google Client Secret và nạp khóa DPAPI theo các bước trên. Nếu chỉ nhấn **Ctrl+C** rồi chạy lại trong cùng cửa sổ, các biến vẫn còn.

## 9. Tạo hai Admin local nếu cần kiểm tra phần quản trị

Trong PowerShell thứ nhất, dừng backend bằng **Ctrl+C**, build JAR rồi chạy script từ thư mục `backend/`. Thay email và tên ví dụ bằng thông tin của thành viên dùng máy đó; script hỏi riêng mật khẩu từng Admin bằng ô nhập ẩn:

```powershell
mvn package
.\scripts\create-admins.ps1 -AdminEmails 'admin1@example.com','admin2@example.com' -AdminNames 'Admin One','Admin Two'
```

Nếu Admin thứ nhất đã tạo nhưng Admin thứ hai thất bại, chạy lại cùng lệnh và thêm `-SecondOnly`. Script từ chối email đã có, không nâng quyền tài khoản cũ. Khởi động backend lại bằng `mvn spring-boot:run` sau khi tạo Admin.

## 10. Tệp không đưa lên GitHub

Giữ lại mã nguồn Java/React, `pom.xml`, `package-lock.json`, SQL bootstrap và tài liệu setup. `.gitignore` đã loại `frontend/.env.local`, các file `.env` thật, `node_modules/`, `frontend/dist/`, `backend/target/`, log và file khóa cục bộ. File khóa `mail-token-key.dpapi` nếu có nằm ngoài repository trong `%APPDATA%\SOLEVA`; không sao chép nó sang máy khác. Database local có tài khoản và token thử nghiệm cũng không được export/commit.

Trước khi commit, chạy `git status --short` và kiểm tra không có file chứa mật khẩu/secret thật. Chia sẻ secret cần thiết cho nhóm bằng trình quản lý mật khẩu hoặc kênh riêng; mỗi người cũng có thể tạo cấu hình SMTP và Google của mình.

## Lịch sử chatbot MongoDB

Lịch sử đầy đủ được lưu riêng trong MongoDB; MariaDB tiếp tục giữ dữ liệu bán hàng, tracking, vector và bộ nhớ làm việc 20 tin. Xem hướng dẫn tại [AI_CHAT_HISTORY.md](AI_CHAT_HISTORY.md). Máy đã có dữ liệu chỉ chạy migration V11 một lần nếu Flyway tắt; không import lại schema. Máy mới dùng SQL schema đã hợp nhất và cấu hình MONGODB_URI.
