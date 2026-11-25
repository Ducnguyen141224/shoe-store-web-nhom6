param(
    [Parameter(Mandatory = $true)][string]$ProjectRoot,
    [string]$StorageRoot
)
$ErrorActionPreference = 'Stop'
$taskProject = [System.IO.Path]::GetFullPath($ProjectRoot)
if (-not (Test-Path -LiteralPath (Join-Path $taskProject 'backend/pom.xml'))) { throw 'ProjectRoot phai la thu muc shoe-store-web-nhom6.' }
if (-not $StorageRoot) { $StorageRoot = Join-Path $taskProject 'backend/uploads/catalog' }
$taskDestination = [System.IO.Path]::GetFullPath($StorageRoot)
& node (Join-Path $PSScriptRoot 'organize-images.mjs') $taskDestination (Join-Path $PSScriptRoot 'media')
if ($LASTEXITCODE -ne 0) { throw 'Khong cai dat duoc anh catalog.' }
Write-Output 'Anh chi luu trong theo-danh-muc. Can backend da ho tro .catalog-200-images.properties.'
