<#
.SYNOPSIS
    Loads local environment variables from .env.local, validates required
    configuration (without printing secrets), optionally tests PostgreSQL
    DNS/TCP connectivity, and starts the Spring Boot backend via Maven Wrapper.

.PARAMETER CheckDb
    Runs a DNS resolution and TCP connectivity check against the PostgreSQL host/port.

.PARAMETER CheckOnly
    Validates environment variables (and DB connectivity if -CheckDb is set) without starting Spring Boot.

.EXAMPLE
    .\start-backend.ps1
    .\start-backend.ps1 -CheckDb
    .\start-backend.ps1 -CheckDb -CheckOnly
#>
[CmdletBinding()]
param(
    [switch]$CheckDb,
    [switch]$CheckOnly
)

$ErrorActionPreference = "Stop"

$RootDir     = Split-Path -Parent $MyInvocation.MyCommand.Path
$EnvFile     = Join-Path $RootDir ".env.local"
$BackendDir  = Join-Path $RootDir "backend\moneyhad"
$OriginalDir = Get-Location

function Test-IsPlaceholder([string]$Value) {
    if ([string]::IsNullOrWhiteSpace($Value)) { return $true }
    $v = $Value.Trim()
    return (
        $v -like "*your-neon-host*" -or
        $v -like "*your_db_*" -or
        $v -like "*your_gmail*" -or
        $v -like "*your_google_ai_studio*" -or
        $v -like "*replace-with-a-strong*"
    )
}

function Write-SecretStatus([string]$Name, [string]$Value, [switch]$Required) {
    if (Test-IsPlaceholder $Value) {
        if ($Required) {
            Write-Host ("  [MISSING] {0}" -f $Name) -ForegroundColor Red
        } else {
            Write-Host ("  [UNSET]   {0}" -f $Name) -ForegroundColor Yellow
        }
        return $false
    }
    Write-Host ("  [OK]      {0} (configured, length: {1})" -f $Name, $Value.Length) -ForegroundColor Green
    return $true
}

try {
    # 1. Load .env.local if present
    if (Test-Path $EnvFile) {
        Write-Host "Loading local environment from .env.local..." -ForegroundColor Cyan
        Get-Content $EnvFile | ForEach-Object {
            $line = $_.Trim()
            if ($line -and -not $line.StartsWith("#")) {
                $parts = $line -split "=", 2
                if ($parts.Length -eq 2) {
                    $name = $parts[0].Trim()
                    $val  = $parts[1].Trim()
                    if (($val.StartsWith('"') -and $val.EndsWith('"')) -or ($val.StartsWith("'") -and $val.EndsWith("'"))) {
                        $val = $val.Substring(1, $val.Length - 2)
                    }
                    [Environment]::SetEnvironmentVariable($name, $val, "Process")
                }
            }
        }
    } else {
        Write-Host "No .env.local found at $EnvFile. Using current shell environment variables." -ForegroundColor Yellow
        Write-Host "Tip: Copy .env.example to .env.local and fill in your credentials once." -ForegroundColor DarkGray
    }

    # 2. Validate required & optional configuration (never print secret values)
    Write-Host "`nValidating configuration (values hidden):" -ForegroundColor Cyan
    $hasErrors = $false

    $dbUrlOk  = Write-SecretStatus "SPRING_DATASOURCE_URL"      $env:SPRING_DATASOURCE_URL -Required
    $dbUserOk = Write-SecretStatus "SPRING_DATASOURCE_USERNAME" $env:SPRING_DATASOURCE_USERNAME -Required
    $dbPassOk = Write-SecretStatus "SPRING_DATASOURCE_PASSWORD" $env:SPRING_DATASOURCE_PASSWORD -Required

    if (-not ($dbUrlOk -and $dbUserOk -and $dbPassOk)) {
        $hasErrors = $true
    }

    # Validate JDBC URL format and extract host/port safely
    $dbHost = $null
    $dbPort = 5432
    if ($dbUrlOk) {
        if ($env:SPRING_DATASOURCE_URL -match '^jdbc:postgresql://([^/:?#]+)(?::(\d+))?/([^?#]+)') {
            $dbHost = $Matches[1]
            if ($Matches[2]) { $dbPort = [int]$Matches[2] }
            Write-Host ("  [OK]      JDBC URL format valid (host: {0}, port: {1})" -f $dbHost, $dbPort) -ForegroundColor Green
        } else {
            Write-Host "  [INVALID] SPRING_DATASOURCE_URL must start with jdbc:postgresql://<host>[:port]/<database>" -ForegroundColor Red
            $hasErrors = $true
        }
    }

    $jwtOk = Write-SecretStatus "APP_JWT_SECRET" $env:APP_JWT_SECRET
    if ($jwtOk -and $env:APP_JWT_SECRET.Length -lt 32) {
        Write-Host "  [WARN]    APP_JWT_SECRET should be at least 32 characters for HS256." -ForegroundColor Yellow
    }

    $provider = if ([string]::IsNullOrWhiteSpace($env:EMAIL_PROVIDER)) { "smtp" } else { $env:EMAIL_PROVIDER.ToLower() }
    Write-Host ("  [INFO]    EMAIL_PROVIDER = {0}" -f $provider) -ForegroundColor Cyan
    if ($provider -eq "brevo") {
        $bKeyOk = Write-SecretStatus "BREVO_API_KEY" $env:BREVO_API_KEY
        $bSenderOk = Write-SecretStatus "BREVO_SENDER_EMAIL" $env:BREVO_SENDER_EMAIL
        if (-not ($bKeyOk -and $bSenderOk)) {
            Write-Host "  [INFO]    Brevo credentials incomplete; OTP email delivery will fail." -ForegroundColor Yellow
        }
    } else {
        $mailUserOk = Write-SecretStatus "SPRING_MAIL_USERNAME" $env:SPRING_MAIL_USERNAME
        $mailPassOk = Write-SecretStatus "SPRING_MAIL_PASSWORD" $env:SPRING_MAIL_PASSWORD
        if (-not ($mailUserOk -and $mailPassOk)) {
            Write-Host "  [INFO]    Gmail SMTP credentials incomplete; OTP email delivery will not work." -ForegroundColor Yellow
        }
    }

    $geminiOk = Write-SecretStatus "GEMINI_API_KEY" $env:GEMINI_API_KEY
    $effectiveModel = if ([string]::IsNullOrWhiteSpace($env:GEMINI_MODEL)) { "gemini-2.5-flash (default)" } else { $env:GEMINI_MODEL }
    Write-Host ("  [INFO]    GEMINI_MODEL = {0}" -f $effectiveModel) -ForegroundColor Cyan
    if (-not $geminiOk) {
        Write-Host "  [INFO]    GEMINI_API_KEY not set; rule-based fallback will be used for AI insights." -ForegroundColor Yellow
    }

    $origin = if ([string]::IsNullOrWhiteSpace($env:APP_FRONTEND_ORIGIN)) { "http://localhost:5173 (default)" } else { $env:APP_FRONTEND_ORIGIN }
    Write-Host ("  [INFO]    APP_FRONTEND_ORIGIN = {0}" -f $origin) -ForegroundColor Cyan

    if ($hasErrors) {
        Write-Host "`nStartup aborted: configure required database variables in .env.local first." -ForegroundColor Red
        exit 1
    }

    # 3. Optional DNS and TCP connectivity check
    if ($CheckDb -and $dbHost) {
        Write-Host "`nTesting PostgreSQL DNS & TCP connectivity..." -ForegroundColor Cyan
        try {
            $addrs = [System.Net.Dns]::GetHostAddresses($dbHost)
            Write-Host ("  [OK]      DNS resolved {0} ({1} address(es))" -f $dbHost, $addrs.Length) -ForegroundColor Green

            $tcp = New-Object System.Net.Sockets.TcpClient
            $iar = $tcp.BeginConnect($dbHost, $dbPort, $null, $null)
            $connected = $iar.AsyncWaitHandle.WaitOne(5000, $false)
            if ($connected -and $tcp.Connected) {
                $tcp.EndConnect($iar)
                $tcp.Close()
                Write-Host ("  [OK]      TCP connection succeeded to {0}:{1}" -f $dbHost, $dbPort) -ForegroundColor Green
            } else {
                $tcp.Close()
                Write-Host ("  [FAIL]    TCP connection timed out to {0}:{1}" -f $dbHost, $dbPort) -ForegroundColor Red
                exit 1
            }
        } catch {
            Write-Host ("  [FAIL]    Connectivity check failed: {0}" -f $_.Exception.Message) -ForegroundColor Red
            exit 1
        }
    }

    if ($CheckOnly) {
        Write-Host "`nValidation complete (-CheckOnly specified; backend not started)." -ForegroundColor Green
        exit 0
    }

    # 4. Start Spring Boot via Maven Wrapper
    Write-Host "`nStarting Finora AI Spring Boot backend on port 8080..." -ForegroundColor Cyan
    Set-Location $BackendDir
    & .\mvnw.cmd spring-boot:run
}
finally {
    Set-Location $OriginalDir
}
