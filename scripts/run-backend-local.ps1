$ErrorActionPreference = "Stop"

$securePassword = Read-Host -Prompt "Enter MySQL root password" -AsSecureString
$bstr = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
try {
    $env:DB_PASSWORD = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)
} finally {
    [System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
    $securePassword.Dispose()
}

$env:DB_USER = "root"
$env:SPRING_PROFILES_ACTIVE = "local"
$env:DB_URL = "jdbc:mysql://localhost:3306/spendwise?serverTimezone=UTC&characterEncoding=UTF-8&useSSL=false&allowPublicKeyRetrieval=true&createDatabaseIfNotExist=true"

$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try {
    $rng.GetBytes($bytes)
} finally {
    $rng.Dispose()
}
$env:JWT_SECRET = -join ($bytes | ForEach-Object { $_.ToString("x2") })

$mvnCommand = Get-Command mvn -ErrorAction SilentlyContinue
if ($mvnCommand) {
    $mvnExecutable = $mvnCommand.Source
} else {
    $fallbackMvn = "C:\Program Files\JetBrains\IntelliJ IDEA 2025.2.4\plugins\maven\lib\maven3\bin\mvn.cmd"
    if (-not (Test-Path $fallbackMvn)) {
        throw "Maven ('mvn') was not found on PATH and fallback was not found at '$fallbackMvn'."
    }
    $mvnExecutable = $fallbackMvn
}

$repoRoot = Split-Path -Parent $PSScriptRoot
$backendDir = Join-Path $repoRoot "backend-spring"

Write-Host "Backend will listen on http://localhost:8000"

Push-Location $backendDir
try {
    & $mvnExecutable spring-boot:run
} finally {
    Pop-Location
}
