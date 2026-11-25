param(
    [Parameter(Mandatory = $true)][string]$ProjectRoot,
    [string]$StorageRoot
)
$ErrorActionPreference = 'Stop'
$taskProject = [System.IO.Path]::GetFullPath($ProjectRoot)
if (-not (Test-Path -LiteralPath (Join-Path $taskProject 'backend/pom.xml'))) { throw 'ProjectRoot phai la thu muc shoe-store-web-nhom6.' }
if (-not $StorageRoot) { $StorageRoot = Join-Path $taskProject 'backend/uploads/catalog' }
$taskDestination = [System.IO.Path]::GetFullPath($StorageRoot)
$taskManifest = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'catalog.json') -Raw -Encoding UTF8 | ConvertFrom-Json
New-Item -ItemType Directory -Path $taskDestination -Force | Out-Null
$taskCount = 0
foreach ($taskProduct in $taskManifest.products) {
    foreach ($taskColor in $taskProduct.colorways) {
        $taskKey = $taskColor.image.key
        if ($taskKey -notmatch '^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\.(jpg|png)$') { throw 'Invalid image key' }
        $taskSource = Join-Path (Join-Path $PSScriptRoot 'media') $taskKey
        if ((Get-FileHash -LiteralPath $taskSource -Algorithm SHA256).Hash.ToLowerInvariant() -ne $taskColor.image.sha256) { throw "Image hash mismatch: $taskKey" }
        $taskTarget = Join-Path $taskDestination $taskKey
        if (Test-Path -LiteralPath $taskTarget) {
            if ((Get-FileHash -LiteralPath $taskTarget -Algorithm SHA256).Hash.ToLowerInvariant() -ne $taskColor.image.sha256) { throw "Existing image differs: $taskKey" }
        } else { Copy-Item -LiteralPath $taskSource -Destination $taskTarget }
        $taskCount++
    }
}
Write-Output "Da kiem tra/copy $taskCount anh vao $taskDestination"
