# Bật OTP đăng ký và đăng nhập Google trên máy local

Các bước dưới đây dùng frontend `http://localhost:5173`, backend `http://localhost:8080` và MariaDB `soleva`. Dùng cùng tên máy `localhost` cho cả hai ứng dụng để trình duyệt gửi Session cookie trong luồng OAuth.

## 1. Cập nhật database đã có dữ liệu

Nếu bắt đầu từ database trống, import `backend/soleva_mariadb.sql` theo [hướng dẫn setup cho thành viên](../TEAM_SETUP.md); file đó đã có `registration_challenges`, không chạy script bổ sung. Chỉ với database cũ đã có dữ liệu nhưng thiếu bảng OTP, mở và chạy `backend/scripts/add-registration-challenges.sql` trong HeidiSQL. Không import lại schema bootstrap vào database đã có dữ liệu. Bảng `external_identities` đã có trong schema trước đó.

## 2. Chuẩn bị tài khoản gửi mã OTP

Backend cần một SMTP sender. Nếu dùng Gmail cá nhân, bật xác minh hai bước và tạo App Password trong tài khoản Google; dùng App Password cho `SMTP_PASSWORD`, không dùng mật khẩu Gmail thường. Tài khoản Google Workspace hoặc tài khoản có Advanced Protection có thể không cho tạo App Password; khi đó dùng SMTP khác. Không gửi mật khẩu hoặc App Password qua chat, không lưu trong repository.

Trong **cùng cửa sổ PowerShell sẽ chạy backend**, đặt các biến môi trường sau. Thay địa chỉ gửi bằng Gmail bạn dùng:

```powershell
$env:MAIL_ENABLED = 'true'
$env:SMTP_HOST = 'smtp.gmail.com'
$env:SMTP_PORT = '587'
$env:SMTP_AUTH = 'true'
$env:SMTP_STARTTLS = 'true'
$env:SMTP_USERNAME = 'dia-chi-gui@gmail.com'
$env:SMTP_FROM = 'dia-chi-gui@gmail.com'
$smtpSecure = Read-Host 'Gmail App Password' -AsSecureString
$env:SMTP_PASSWORD = [System.Net.NetworkCredential]::new('', $smtpSecure).Password
$env:APP_FRONTEND_URL = 'http://localhost:5173'
```

Nếu chưa có `MAIL_TOKEN_KEY`, tạo khóa một lần và giữ lại an toàn để dùng ở các lần chạy sau. Thay khóa khi đang có email bảo mật chờ gửi sẽ làm các payload cũ không giải mã được.

```powershell
$keyBytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($keyBytes)
$rng.Dispose()
$env:MAIL_TOKEN_KEY = [Convert]::ToBase64String($keyBytes)
```

Trên Windows, có thể lưu khóa bằng DPAPI của tài khoản hiện tại, bên ngoài repository:

```powershell
$keyDir = Join-Path $env:APPDATA 'SOLEVA'
New-Item -ItemType Directory -Path $keyDir -Force | Out-Null
$keyFile = Join-Path $keyDir 'mail-token-key.dpapi'
$secureKey = ConvertTo-SecureString -String $env:MAIL_TOKEN_KEY -AsPlainText -Force
$secureKey | ConvertFrom-SecureString | Set-Content -LiteralPath $keyFile
Remove-Variable secureKey
Set-Clipboard -Value 'CLEARED'
Test-Path -LiteralPath $keyFile
```

Lần sau mở PowerShell bằng cùng tài khoản Windows trên cùng máy, nạp lại khóa trước khi chạy backend:

```powershell
$keyFile = Join-Path $env:APPDATA 'SOLEVA\mail-token-key.dpapi'
$secureKey = Get-Content -LiteralPath $keyFile | ConvertTo-SecureString
$env:MAIL_TOKEN_KEY = [System.Net.NetworkCredential]::new('', $secureKey).Password
Remove-Variable secureKey
```

File DPAPI chỉ giải mã được bằng tài khoản Windows đã tạo nó trên máy này. Nếu cần mang khóa sang máy khác, lưu bản sao trong trình quản lý mật khẩu riêng thay vì đưa vào Git hoặc chat.

`DB_PASSWORD` và các biến database đang dùng vẫn cần có trong cửa sổ PowerShell này. Khởi động lại backend sau khi đặt biến. Đăng ký bằng email sẽ trả 503 nếu SMTP hoặc khóa mã hóa chưa sẵn sàng.

## 3. Tạo OAuth client cho Google

Trong Google Cloud Console, cấu hình OAuth consent screen và tạo **OAuth Client ID** loại **Web application**. Thêm redirect URI chính xác:

```text
http://localhost:8080/login/oauth2/code/google
```

Nếu ứng dụng còn ở chế độ thử nghiệm, thêm tài khoản Google dùng thử vào danh sách test users theo hướng dẫn trên màn hình cấu hình. Sao chép Client ID và Client Secret vào biến môi trường ở bước 4. Không dán secret vào chat.

## 4. Bật Google

Đặt các biến sau trong cùng cửa sổ PowerShell chạy backend. Dùng `Read-Host -AsSecureString` cho Client Secret:

```powershell
$env:OAUTH_PUBLIC_URL = 'http://localhost:8080'
$env:GOOGLE_CLIENT_ID = 'client-id-cua-google'
$googleSecure = Read-Host 'Google Client Secret' -AsSecureString
$env:GOOGLE_CLIENT_SECRET = [System.Net.NetworkCredential]::new('', $googleSecure).Password
$env:OAUTH_ENABLED = 'true'
```

Khởi động lại backend. Mở `http://localhost:8080/api/v1/auth/social-providers`; phản hồi phải có `google`. Frontend dùng URL do backend trả về, không ghi cứng địa chỉ backend trong mã React.

Trang đăng nhập luôn hiển thị lựa chọn Google. Nút ở trạng thái chưa khả dụng khi backend chưa cấu hình OAuth.

## 5. Thử lần lượt

1. Với email **chưa có tài khoản**, đăng ký bằng email/mật khẩu. Kiểm tra Gmail, nhập mã 6 số ở trang xác thực, rồi đăng nhập. Mã hết hạn sau 10 phút; sau 5 lần sai phải chờ mã hết hạn. Nút gửi lại khả dụng sau 60 giây.
2. Ở trang đăng nhập, thử Google bằng email mới. Tài khoản SOLEVA được tạo với số điện thoại trống; có thể bổ sung trong trang tài khoản hoặc khi đặt hàng.
   Sau khi đăng nhập, mở **Tài khoản → Tạo mật khẩu** và yêu cầu liên kết qua email. Mở liên kết, đặt mật khẩu SOLEVA rồi đăng nhập lại. Thử cả Google và email/mật khẩu; mục này chuyển thành **Đổi mật khẩu**.
3. Dùng email đã đăng ký bằng mật khẩu để thử Google. Hệ thống phải từ chối tự liên kết. Đăng nhập bằng mật khẩu, mở **Thông tin cá nhân → Tài khoản liên kết**, rồi chọn Google để liên kết. Đăng xuất và thử đăng nhập bằng Google.
4. Nếu thấy `redirect_uri_mismatch`, kiểm tra URI trong Google và `OAUTH_PUBLIC_URL` có cùng scheme, host, port và path. Nếu bị lỗi Session/state, dùng `localhost` nhất quán cho frontend và backend.

Việc biên dịch thành công không chứng minh đăng nhập Google thật đã hoạt động; cần chạy thử với ứng dụng OAuth của nhóm.
