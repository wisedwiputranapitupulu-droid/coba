<<<<<<< HEAD
$ErrorActionPreference = "Stop"

$plainKey = $null
$previousKey = [Environment]::GetEnvironmentVariable("GEMINI_API_KEY", "Process")
$previousModel = [Environment]::GetEnvironmentVariable("GEMINI_MODEL", "Process")
$exitCode = 0

try {
    $fileKey = ""
    $fileModel = ""
    $envFile = Join-Path $PSScriptRoot ".env"
    if (Test-Path -LiteralPath $envFile) {
        foreach ($line in Get-Content -LiteralPath $envFile) {
            if ($line -match '^\s*GEMINI_API_KEY\s*=\s*(.*)$') {
                $fileKey = $Matches[1].Trim().Trim('"').Trim("'").Replace("`r", "").Replace("`n", "")
            }
            elseif ($line -match '^\s*GEMINI_MODEL\s*=\s*(.*)$') {
                $fileModel = $Matches[1].Trim().Trim('"').Trim("'").TrimEnd('.')
            }
        }
    }

    $plainKey = $previousKey
    if (-not [string]::IsNullOrWhiteSpace($plainKey)) {
        $plainKey = $plainKey.Trim().Trim('"').Trim("'").Replace("`r", "").Replace("`n", "")
    }
    if ([string]::IsNullOrWhiteSpace($plainKey)) { $plainKey = $fileKey }
    if ([string]::IsNullOrWhiteSpace($plainKey)) {
        Write-Host "Salin API key Google AI Studio ke clipboard."
        $null = Read-Host "Setelah key tersalin, tekan Enter (key tidak perlu ditempel di sini)"
        $plainKey = (Get-Clipboard -Raw).Trim().Trim('"').Trim("'").Replace("`r", "").Replace("`n", "")
        Set-Clipboard -Value " "
    }
    if ([string]::IsNullOrWhiteSpace($plainKey)) {
        throw "API key kosong. Isi GEMINI_API_KEY di .env, set environment variable, atau salin key ke clipboard."
    }
    if ($plainKey.Length -lt 20) {
        throw "API key terlalu pendek ($($plainKey.Length) karakter). Periksa konfigurasi lokal."
    }
    if ($plainKey -match '\s') {
        throw "API key mengandung spasi atau baris baru. Periksa konfigurasi lokal."
    }
    $env:GEMINI_API_KEY = $plainKey
    Write-Host "API key diterima ($($plainKey.Length) karakter); nilainya tidak ditampilkan."

    if (-not [string]::IsNullOrWhiteSpace($fileModel)) {
        $env:GEMINI_MODEL = $fileModel
    }
    elseif (-not [string]::IsNullOrWhiteSpace($previousModel)) {
        $env:GEMINI_MODEL = $previousModel.Trim().Trim('"').Trim("'").TrimEnd('.')
    }

    Set-Location $PSScriptRoot
    $port = 8081
    while (Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue) {
        $port++
    }

    Write-Host "Menjalankan aplikasi di http://localhost:$port"
    & (Join-Path $PSScriptRoot "mvnw.cmd") "-Dspring-boot.run.arguments=--server.port=$port" spring-boot:run
    $exitCode = $LASTEXITCODE
}
finally {
    if ($null -eq $previousKey) {
        Remove-Item Env:GEMINI_API_KEY -ErrorAction SilentlyContinue
    }
    else {
        $env:GEMINI_API_KEY = $previousKey
    }
    if ($null -eq $previousModel) {
        Remove-Item Env:GEMINI_MODEL -ErrorAction SilentlyContinue
    }
    else {
        $env:GEMINI_MODEL = $previousModel
    }

    $plainKey = $null
}

exit $exitCode
=======
$ErrorActionPreference = "Stop"

$plainKey = $null
$previousKey = [Environment]::GetEnvironmentVariable("GEMINI_API_KEY", "Process")
$previousModel = [Environment]::GetEnvironmentVariable("GEMINI_MODEL", "Process")
$exitCode = 0

try {
    $fileKey = ""
    $fileModel = ""
    $envFile = Join-Path $PSScriptRoot ".env"
    if (Test-Path -LiteralPath $envFile) {
        foreach ($line in Get-Content -LiteralPath $envFile) {
            if ($line -match '^\s*GEMINI_API_KEY\s*=\s*(.*)$') {
                $fileKey = $Matches[1].Trim().Trim('"').Trim("'").Replace("`r", "").Replace("`n", "")
            }
            elseif ($line -match '^\s*GEMINI_MODEL\s*=\s*(.*)$') {
                $fileModel = $Matches[1].Trim().Trim('"').Trim("'").TrimEnd('.')
            }
        }
    }

    $plainKey = $previousKey
    if (-not [string]::IsNullOrWhiteSpace($plainKey)) {
        $plainKey = $plainKey.Trim().Trim('"').Trim("'").Replace("`r", "").Replace("`n", "")
    }
    if ([string]::IsNullOrWhiteSpace($plainKey)) { $plainKey = $fileKey }
    if ([string]::IsNullOrWhiteSpace($plainKey)) {
        Write-Host "Salin API key Google AI Studio ke clipboard."
        $null = Read-Host "Setelah key tersalin, tekan Enter (key tidak perlu ditempel di sini)"
        $plainKey = (Get-Clipboard -Raw).Trim().Trim('"').Trim("'").Replace("`r", "").Replace("`n", "")
        Set-Clipboard -Value " "
    }
    if ([string]::IsNullOrWhiteSpace($plainKey)) {
        throw "API key kosong. Isi GEMINI_API_KEY di .env, set environment variable, atau salin key ke clipboard."
    }
    if ($plainKey.Length -lt 20) {
        throw "API key terlalu pendek ($($plainKey.Length) karakter). Periksa konfigurasi lokal."
    }
    if ($plainKey -match '\s') {
        throw "API key mengandung spasi atau baris baru. Periksa konfigurasi lokal."
    }
    $env:GEMINI_API_KEY = $plainKey
    Write-Host "API key diterima ($($plainKey.Length) karakter); nilainya tidak ditampilkan."

    if (-not [string]::IsNullOrWhiteSpace($fileModel)) {
        $env:GEMINI_MODEL = $fileModel
    }
    elseif (-not [string]::IsNullOrWhiteSpace($previousModel)) {
        $env:GEMINI_MODEL = $previousModel.Trim().Trim('"').Trim("'").TrimEnd('.')
    }

    Set-Location $PSScriptRoot
    $port = 8081
    while (Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue) {
        $port++
    }

    Write-Host "Menjalankan aplikasi di http://localhost:$port"
    & (Join-Path $PSScriptRoot "mvnw.cmd") "-Dspring-boot.run.arguments=--server.port=$port" spring-boot:run
    $exitCode = $LASTEXITCODE
}
finally {
    if ($null -eq $previousKey) {
        Remove-Item Env:GEMINI_API_KEY -ErrorAction SilentlyContinue
    }
    else {
        $env:GEMINI_API_KEY = $previousKey
    }
    if ($null -eq $previousModel) {
        Remove-Item Env:GEMINI_MODEL -ErrorAction SilentlyContinue
    }
    else {
        $env:GEMINI_MODEL = $previousModel
    }

    $plainKey = $null
}

exit $exitCode
>>>>>>> 9929a62a5e120d3671ecc882dc444cfce8c455b0
