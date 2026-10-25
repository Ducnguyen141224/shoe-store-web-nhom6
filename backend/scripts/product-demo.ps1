param([string]$BaseUrl = 'http://localhost:8080/api/v1')

$ErrorActionPreference = 'Stop'
$BaseUrl = $BaseUrl.TrimEnd('/')
if ([string]::IsNullOrWhiteSpace($env:APP_DEV_ADMIN_PASSWORD)) {
    throw 'Set APP_DEV_ADMIN_PASSWORD to the same password used by the dev profile.'
}

$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$csrf = Invoke-RestMethod -Uri "$BaseUrl/auth/csrf" -WebSession $session
$credentials = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("admin:$($env:APP_DEV_ADMIN_PASSWORD)"))
$headers = @{ Authorization = "Basic $credentials" }
$headers[$csrf.headerName] = $csrf.token

function Invoke-ProductApi([string]$Method, [string]$Path, $Body) {
    $arguments = @{ Uri = "$BaseUrl$Path"; Method = $Method; WebSession = $session; Headers = $headers }
    if ($null -ne $Body) {
        $arguments.ContentType = 'application/json; charset=utf-8'
        $arguments.Body = [Text.Encoding]::UTF8.GetBytes((ConvertTo-Json $Body))
    }
    Invoke-RestMethod @arguments
}

$suffix = [guid]::NewGuid().ToString('N').Substring(0, 10)
$category = Invoke-ProductApi POST '/admin/categories' @{
    code = "DEMO-$suffix"; name = 'Danh mục demo N02'; slug = "demo-$suffix"; active = $true
}
$body = @{
    categoryId = $category.id; code = "SHOE-$suffix"; name = 'Giày demo N02'; slug = "shoe-$suffix"
    description = 'Giày chạy bộ'; material = 'Vải dệt'; gender = 'UNISEX'; price = 890000; compareAtPrice = 1090000
}
$created = Invoke-ProductApi POST '/admin/products' $body
if ($created.lifecycleStatus -ne 'DRAFT') { throw 'New products must be DRAFT.' }

$read = Invoke-ProductApi GET "/admin/products/$($created.id)" $null
$publicPage = Invoke-ProductApi GET "/products?q=$($created.code)" $null
if ($publicPage.totalElements -ne 0) { throw 'Draft product leaked to the public API.' }

$body.name = 'Giày demo đã sửa'
$body['version'] = $read.version
$updated = Invoke-ProductApi PUT "/admin/products/$($created.id)" $body
if ($updated.name -ne $body.name) { throw 'Update failed.' }
$inactive = Invoke-ProductApi PATCH "/admin/products/$($created.id)/status" @{
    lifecycleStatus = 'INACTIVE'; version = $updated.version
}

# Sản phẩm vừa tạo chưa có N03/N06, nên publish phải báo thiếu biến thể và ảnh chính.
try {
    $null = Invoke-ProductApi POST "/admin/products/$($created.id)/publish" @{ version = $inactive.version }
    throw 'Publish unexpectedly succeeded without variants and images.'
} catch {
    if ([int]$_.Exception.Response.StatusCode -ne 409) { throw }
    $problem = $_.ErrorDetails.Message | ConvertFrom-Json
    if ($problem.code -ne 'PUBLISH_INCOMPLETE' -or $problem.missingFields -notcontains 'variants' -or $problem.missingFields -notcontains 'primaryImage') {
        throw 'Publish did not report the expected missing dependencies.'
    }
}

$null = Invoke-ProductApi DELETE "/admin/products/$($created.id)?version=$($inactive.version)" $null
$null = Invoke-ProductApi DELETE "/admin/categories/$($category.id)" $null
Write-Host "N02 passed: draft create/read/update, public visibility, INACTIVE, publish guard, delete (id=$($created.id))."
