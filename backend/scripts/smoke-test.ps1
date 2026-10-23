param(
    [string]$ApiBaseUrl = 'http://localhost:8080/api/v1',
    [string]$CouponCode = 'SOLEVA10'
)
$ErrorActionPreference = 'Stop'
$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$csrfHeaders = @{}

function Invoke-StoreApi {
    param([string]$Method, [string]$Path, $Payload = $null, [hashtable]$ExtraHeaders = @{})
    $headers = @{}
    foreach ($name in $csrfHeaders.Keys) { $headers[$name] = $csrfHeaders[$name] }
    foreach ($name in $ExtraHeaders.Keys) { $headers[$name] = $ExtraHeaders[$name] }
    $request = @{ Uri = "$ApiBaseUrl$Path"; Method = $Method; WebSession = $session; Headers = $headers }
    if ($null -ne $Payload) {
        $request.ContentType = 'application/json; charset=utf-8'
        $request.Body = [System.Text.Encoding]::UTF8.GetBytes(($Payload | ConvertTo-Json -Depth 10))
    }
    try { Invoke-RestMethod @request }
    catch { throw "HTTP $Method $Path failed: $($_.Exception.Message)" }
}
function Update-Csrf {
    $token = Invoke-StoreApi 'GET' '/auth/csrf'
    $script:csrfHeaders = @{ $token.headerName = $token.token }
}
function Assert-Check([bool]$Condition, [string]$Message) {
    if (-not $Condition) { throw "Check failed: $Message" }
}

Write-Host 'This creates a customer and a real COD order in the selected local/test database.'
$health = Invoke-StoreApi 'GET' '/health'
Assert-Check ($health.status -eq 'UP') 'Backend health'
Update-Csrf
$catalog = Invoke-StoreApi 'GET' '/products?size=100'
$selectedVariant = $null
$selectedProduct = $null
foreach ($product in $catalog) {
    $available = @($product.variants | Where-Object { $_.active -and $_.stock -gt 0 })
    if ($product.active -and $available.Count -gt 0) {
        $selectedVariant = $available[0]
        $selectedProduct = $product
        break
    }
}
Assert-Check ($null -ne $selectedVariant) 'At least one available variant (restock via admin if needed)'
$initial = Invoke-StoreApi 'GET' '/cart'
$cart = Invoke-StoreApi 'PUT' "/cart/items/$($selectedVariant.id)" @{ quantity = 1; expectedCartVersion = $initial.cartVersion }
$null = Invoke-StoreApi 'PUT' "/wishlist/$($selectedProduct.id)"

$email = "smoke-$([Guid]::NewGuid().ToString('N'))@example.test"
$password = [Guid]::NewGuid().ToString('N')
$null = Invoke-StoreApi 'POST' '/auth/register' @{ fullName = 'Smoke Test'; email = $email; password = $password }
$null = Invoke-RestMethod -Uri "$ApiBaseUrl/auth/login" -Method POST -WebSession $session -Headers $csrfHeaders `
    -ContentType 'application/x-www-form-urlencoded' -Body @{ email = $email; password = $password }
Update-Csrf
$cart = Invoke-StoreApi 'GET' '/cart'
Assert-Check ($cart.count -eq 1) 'Guest cart survives login'
$wishlist = Invoke-StoreApi 'GET' '/me/wishlist'
Assert-Check (@($wishlist | Where-Object { $_.id -eq $selectedProduct.id }).Count -eq 1) 'Guest wishlist merges on login'
if (-not [string]::IsNullOrWhiteSpace($CouponCode)) {
    $cart = Invoke-StoreApi 'PUT' '/cart/coupon' @{ code = $CouponCode; expectedCartVersion = $cart.cartVersion }
}
$quote = Invoke-StoreApi 'POST' '/checkout/quote'
Assert-Check ($cart.totals.totalAmount -eq $quote.cart.totals.totalAmount) 'Cart and checkout totals agree'
$request = @{ quoteToken = $quote.quoteToken; recipient = 'Smoke Test'; phone = '0901234567'; address = 'Local test address'; paymentMethod = 'COD' }
$key = [Guid]::NewGuid().ToString()
$order = Invoke-StoreApi 'POST' '/orders' $request @{ 'Idempotency-Key' = $key }
$retry = Invoke-StoreApi 'POST' '/orders' $request @{ 'Idempotency-Key' = $key }
Assert-Check ($order.id -eq $retry.id) 'Retry returns the same order'
$cart = Invoke-StoreApi 'GET' '/cart'
Assert-Check ($cart.count -eq 0) 'Cart clears only after successful order'
Write-Host "PASS: order=$($order.orderCode), total=$($order.totals.totalAmount) VND, payment=$($order.paymentStatus)"
Write-Host 'Verified: cookie/CSRF, login keeps cart, wishlist merge, coupon, quote, COD, idempotent retry.'
