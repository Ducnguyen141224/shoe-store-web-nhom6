$ErrorActionPreference = 'Stop'
$taskRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$taskPack = Join-Path $taskRoot 'output/catalog-200'
$taskManifest = Get-Content -LiteralPath (Join-Path $taskPack 'catalog.json') -Raw -Encoding UTF8 | ConvertFrom-Json
$taskZipPath = Join-Path $taskPack 'soleva-200-san-pham-thuc.zip'
if (Test-Path -LiteralPath $taskZipPath) { throw 'Archive already exists; choose a new archive path before rebuilding.' }
Add-Type -AssemblyName System.IO.Compression.FileSystem
$taskZip = [System.IO.Compression.ZipFile]::Open($taskZipPath, [System.IO.Compression.ZipArchiveMode]::Create)
try {
    foreach ($taskName in @('README.txt','install-images.ps1','organize-images.mjs','01_import_catalog.sql','02_demo_stock.sql','03_hide_old_placeholder_products.sql','04_verify.sql','catalog.json','products.csv','verification.json')) {
        [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($taskZip, (Join-Path $taskPack $taskName), $taskName, [System.IO.Compression.CompressionLevel]::Optimal) | Out-Null
    }
    foreach ($taskProduct in $taskManifest.products) {
        foreach ($taskColor in $taskProduct.colorways) {
            $taskKey = $taskColor.image.key
            if ($taskKey -notmatch '^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\.(jpg|png)$') { throw 'Invalid image key' }
            [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($taskZip, (Join-Path (Join-Path $taskPack 'media') $taskKey), "media/$taskKey", [System.IO.Compression.CompressionLevel]::Optimal) | Out-Null
        }
    }
} finally { $taskZip.Dispose() }
Get-Item -LiteralPath $taskZipPath | Select-Object FullName,Length
