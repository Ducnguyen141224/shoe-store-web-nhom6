param(
    [Parameter(Mandatory = $true)][string[]]$AdminEmails,
    [Parameter(Mandatory = $true)][string[]]$AdminNames,
    [switch]$SecondOnly
)

$ErrorActionPreference = 'Stop'
if ($AdminEmails.Count -ne 2 -or $AdminNames.Count -ne 2) {
    throw 'Provide exactly two admin emails and two matching display names.'
}
if ([string]::IsNullOrWhiteSpace($AdminEmails[0]) -or
    [string]::IsNullOrWhiteSpace($AdminEmails[1]) -or
    [string]::IsNullOrWhiteSpace($AdminNames[0]) -or
    [string]::IsNullOrWhiteSpace($AdminNames[1])) {
    throw 'Admin emails and display names cannot be blank.'
}
if ($AdminEmails[0].Trim().Equals($AdminEmails[1].Trim(), [System.StringComparison]::OrdinalIgnoreCase)) {
    throw 'Admin emails must be different.'
}
$backendRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
$jarPath = Join-Path $backendRoot 'target/soleva-backend-0.0.1-SNAPSHOT.jar'

if (-not (Test-Path -LiteralPath $jarPath -PathType Leaf)) {
    throw 'Build backend first with mvn package.'
}
$dbPasswordFromEnvironment = -not [string]::IsNullOrWhiteSpace($env:DB_PASSWORD)
if (-not $dbPasswordFromEnvironment) {
    $secureDbPassword = Read-Host 'MariaDB password for soleva' -AsSecureString
    $dbPasswordPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureDbPassword)
    try {
        $env:DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($dbPasswordPointer)
    } finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($dbPasswordPointer)
        $secureDbPassword = $null
    }
    if ([string]::IsNullOrWhiteSpace($env:DB_PASSWORD)) {
        Remove-Item -LiteralPath Env:DB_PASSWORD -ErrorAction SilentlyContinue
        throw 'MariaDB password is required.'
    }
}

$admins = @(
    @{ Email = $AdminEmails[0].Trim(); FullName = $AdminNames[0].Trim() },
    @{ Email = $AdminEmails[1].Trim(); FullName = $AdminNames[1].Trim() }
)
if ($SecondOnly) { $admins = @($admins[1]) }

try {
foreach ($admin in $admins) {
    $securePassword = Read-Host "Password for $($admin.Email)" -AsSecureString
    $secureConfirmation = Read-Host "Confirm password for $($admin.Email)" -AsSecureString
    $passwordPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
    $confirmPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureConfirmation)
    try {
        $password = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordPointer)
        $confirmation = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($confirmPointer)
        if ($password -cne $confirmation) { throw 'Passwords do not match.' }
        if ($password.Length -lt 8 -or $password.Length -gt 128) {
            throw 'Password must contain 8-128 characters.'
        }
        $env:ADMIN_BOOTSTRAP_EMAIL = $admin.Email
        $env:ADMIN_BOOTSTRAP_FULL_NAME = $admin.FullName
        $env:ADMIN_BOOTSTRAP_PASSWORD = $password
        & java -jar $jarPath --spring.profiles.active=provision-admin --spring.main.web-application-type=none
        if ($LASTEXITCODE -ne 0) { throw "Admin creation failed for $($admin.Email)." }
    } finally {
        Remove-Item -LiteralPath Env:ADMIN_BOOTSTRAP_EMAIL -ErrorAction SilentlyContinue
        Remove-Item -LiteralPath Env:ADMIN_BOOTSTRAP_FULL_NAME -ErrorAction SilentlyContinue
        Remove-Item -LiteralPath Env:ADMIN_BOOTSTRAP_PASSWORD -ErrorAction SilentlyContinue
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPointer)
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($confirmPointer)
        $password = $null
        $confirmation = $null
    }
}
} finally {
    if (-not $dbPasswordFromEnvironment) {
        Remove-Item -LiteralPath Env:DB_PASSWORD -ErrorAction SilentlyContinue
    }
}
