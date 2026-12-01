[CmdletBinding()]
param(
    [string]$ToolsDirectory = (Join-Path $env:TEMP 'essl-api-tools'),
    [ValidateRange(1024, 65535)]
    [int]$ApiPort = 8080,
    [switch]$Verify,
    [switch]$BuildOnly,
    [switch]$Demo
)

$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
$pom = Join-Path $project 'backend-spring-boot/pom.xml'

function Get-PortableToolDirectory([string]$Pattern) {
    $directory = Get-ChildItem -LiteralPath $ToolsDirectory -Directory -Filter $Pattern |
        Sort-Object Name -Descending | Select-Object -First 1
    if (!$directory) { throw "Missing portable tool matching '$Pattern' in '$ToolsDirectory'. See the local testing instructions in README.md." }
    return $directory.FullName
}

if (!(Test-Path -LiteralPath $ToolsDirectory -PathType Container)) {
    throw "Portable tools directory '$ToolsDirectory' is missing. See the local testing instructions in README.md."
}
$jdk = Get-PortableToolDirectory 'jdk-17*'
$maven = Get-PortableToolDirectory 'apache-maven-*'
$java = Join-Path $jdk 'bin/java.exe'
if (!$BuildOnly) {
    $apiListener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, $ApiPort)
    try { $apiListener.Start() }
    catch { throw "Port $ApiPort is in use. Choose another local port with -ApiPort." }
    finally { $apiListener.Stop() }
}

$runRoot = Join-Path $env:TEMP 'essl-attendance-test'
$null = New-Item -ItemType Directory -Path $runRoot -Force
$run = (New-Item -ItemType Directory -Path (Join-Path $runRoot ([guid]::NewGuid().ToString()))).FullName
$jar = Join-Path $run 'build/attendance-api-1.0.0.jar'
$envKeys = @('JAVA_HOME','SERVER_ADDRESS','DB_HOST','DB_PORT','DB_NAME','DB_USER','DB_PASSWORD','DB_ENCRYPT','DB_TRUST_SERVER_CERTIFICATE','CORS_ALLOWED_ORIGINS')
$previous = @{}
foreach ($key in $envKeys) { $previous[$key] = [Environment]::GetEnvironmentVariable($key, 'Process') }
$api = $null

try {
    $env:JAVA_HOME = $jdk
    if (!$env:DB_PORT) { $env:DB_PORT = '1433' }
    if (!$env:DB_ENCRYPT) { $env:DB_ENCRYPT = 'true' }
    if (!$env:DB_TRUST_SERVER_CERTIFICATE) { $env:DB_TRUST_SERVER_CERTIFICATE = 'true' }
    $env:SERVER_ADDRESS = '127.0.0.1'
    $env:CORS_ALLOWED_ORIGINS = ''

    & (Join-Path $maven 'bin/mvn.cmd') -B -f $pom "-Dattendance.build.directory=$run/build" package
    if ($LASTEXITCODE -ne 0) { throw 'API build failed.' }
    if ($BuildOnly) {
        Write-Host "API JAR generated: $jar"
        return
    }

    if (!$Demo -and !$env:DB_HOST) {
        $hostInput = Read-Host 'SQL Server host (local-test requires 127.0.0.1; press Enter for default)'
        $env:DB_HOST = if ([string]::IsNullOrWhiteSpace($hostInput)) { '127.0.0.1' } else { $hostInput.Trim() }
    }
    if (!$Demo -and !$env:DB_NAME) { $env:DB_NAME = Read-Host 'SQL Server database name' }
    if (!$Demo -and !$env:DB_USER) { $env:DB_USER = Read-Host 'SQL Server username' }
    if (!$Demo -and !$env:DB_PASSWORD) {
        $securePassword = Read-Host 'SQL Server password' -AsSecureString
        $passwordPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
        try { $env:DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordPointer) }
        finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPointer) }
    }
    if (!$Demo -and (!$env:DB_HOST -or !$env:DB_NAME -or !$env:DB_USER -or !$env:DB_PASSWORD)) {
        throw 'SQL Server host, database name, username, and password are required to start the API.'
    }
    if (!$Demo -and $env:DB_HOST -ne '127.0.0.1') {
        throw 'The local-test profile only permits DB_HOST=127.0.0.1. Use a local SQL Server instance.'
    }
    $profile = if ($Demo) { 'demo' } else { 'local-test' }
    if ($Demo) { $env:DB_HOST = '127.0.0.1' }

    $api = Start-Process $java -ArgumentList @(
        '-jar', ('"{0}"' -f $jar), "--spring.profiles.active=$profile",
        '--server.address=127.0.0.1', "--server.port=$ApiPort"
    ) -WindowStyle Hidden -PassThru -RedirectStandardOutput "$run/api.out" -RedirectStandardError "$run/api.err"
    $base = "http://127.0.0.1:$ApiPort/api/v1/attendance"
    $query = 'fromDate=2026-11-25&toDate=2026-11-25&employeeCode=MANUAL-001'
    $ready = $false
    for ($attempt = 0; $attempt -lt 30 -and !$api.HasExited; $attempt++) {
        try {
            $logs = Invoke-RestMethod -Uri "$base/logs?$query" -TimeoutSec 3
            if ($logs.totalElements -ge 2) { $ready = $true; break }
        } catch { Start-Sleep -Seconds 1 }
    }
    if (!$ready) { throw 'The API did not connect to SQL Server or return the expected test punches. Check that the schema and fixture are loaded.' }

    if ($Verify) {
        $health = Invoke-RestMethod "http://127.0.0.1:$ApiPort/actuator/health/readiness"
        $summary = Invoke-RestMethod "$base/daily-summary?$query"
        $filters = Invoke-RestMethod "$base/filters"
        $csv = Invoke-WebRequest -UseBasicParsing "$base/logs/export?$query"
        if ($health.status -ne 'UP' -or $summary.items[0].status -ne 'COMPLETE' -or
            $summary.items[0].workingMinutes -ne 510 -or $filters.devices -notcontains 'Test Annex' -or
            ($csv.Content -split 'MANUAL-001').Count -ne 5 -or
            $csv.Headers['Cache-Control'] -notmatch 'no-store') {
            throw 'One or more attendance smoke checks failed.'
        }
        Write-Host 'Passed attendance endpoints, API readiness, and no-store response checks.'
        return
    }

    if ($Demo) {
        Write-Host 'Local demo API is ready with fixed synthetic records only (no SQL Server).'
    } else {
        Write-Host 'Local attendance API is ready against SQL Server.'
    }
    Write-Host 'Open these URLs in Postman:'
    Write-Host "$base/logs?$query"
    Write-Host "$base/daily-summary?$query"
    Write-Host "$base/filters"
    Write-Host "$base/logs/export?$query"
    Write-Host "Logs: $run"
    Write-Host 'Press Enter in this PowerShell window to stop the API.'
    $null = Read-Host
} catch {
    Write-Host "Test logs: $run"
    throw
} finally {
    if ($api -and !$api.HasExited) { Stop-Process -InputObject $api -ErrorAction SilentlyContinue }
    foreach ($key in $envKeys) { [Environment]::SetEnvironmentVariable($key, $previous[$key], 'Process') }
}
