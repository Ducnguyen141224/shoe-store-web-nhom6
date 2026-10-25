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

function Invoke-CategoryApi([string]$Method, [string]$Path, $Body) {
    $arguments = @{
        Uri = "$BaseUrl$Path"
        Method = $Method
        WebSession = $session
        Headers = $headers
    }
    if ($null -ne $Body) {
        $arguments.ContentType = 'application/json; charset=utf-8'
        $arguments.Body = [Text.Encoding]::UTF8.GetBytes((ConvertTo-Json $Body))
    }
    Invoke-RestMethod @arguments
}

$code = 'DEMO-' + [guid]::NewGuid().ToString('N').Substring(0, 10)
$body = @{ code = $code; name = 'Giày chạy bộ'; slug = $code.ToLowerInvariant(); description = 'Danh mục demo N01'; active = $true }
$created = Invoke-CategoryApi POST '/admin/categories' $body
$id = $created.id
if (!$id) { throw 'Create did not return a category id.' }

$read = Invoke-CategoryApi GET "/categories/$id" $null
if ($read.code -ne $code) { throw 'Read returned the wrong category.' }

$body.name = 'Giày chạy bộ đã sửa'
$updated = Invoke-CategoryApi PUT "/admin/categories/$id" $body
if ($updated.name -ne $body.name) { throw 'Update failed.' }

$null = Invoke-CategoryApi PATCH "/admin/categories/$id/status" @{ active = $false }
$hiddenPage = Invoke-CategoryApi GET "/categories?q=$code" $null
if ($hiddenPage.totalElements -ne 0) { throw 'Hidden category is still visible to the public.' }

$shown = Invoke-CategoryApi PATCH "/admin/categories/$id/status" @{ active = $true }
if (!$shown.active) { throw 'Showing the category failed.' }

$null = Invoke-CategoryApi DELETE "/admin/categories/$id" $null
Write-Host "N01 passed: create, read, update, hide, show, delete (id=$id)."
