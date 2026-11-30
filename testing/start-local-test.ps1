[CmdletBinding()]
param(
    [string]$ToolsDirectory = (Join-Path $env:TEMP 'essl-api-tools'),
    [ValidateRange(1024, 65535)]
    [int]$ApiPort = 8080,
    [switch]$Verify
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

function Get-LoopbackPort {
    $listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, 0)
    $listener.Start()
    try { return $listener.LocalEndpoint.Port } finally { $listener.Stop() }
}

if (!(Test-Path -LiteralPath $ToolsDirectory -PathType Container)) {
    throw "Portable tools directory '$ToolsDirectory' is missing. See the local testing instructions in README.md."
}

$jdk = Get-PortableToolDirectory 'jdk-17*'
$maria = Get-PortableToolDirectory 'mariadb-*'
$bin = Join-Path $maria 'bin'
$java = Join-Path $jdk 'bin/java.exe'
$apiListener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, $ApiPort)
try { $apiListener.Start() }
catch { throw "Port $ApiPort is in use. Choose another local port with -ApiPort." }
finally { $apiListener.Stop() }

$runRoot = Join-Path $env:TEMP 'essl-attendance-test'
$null = New-Item -ItemType Directory -Path $runRoot -Force
$run = (New-Item -ItemType Directory -Path (Join-Path $runRoot ([guid]::NewGuid().ToString()))).FullName
$jar = Join-Path $run 'build/attendance-api-1.0.0.jar'
$data = Join-Path $run 'data'
$dbPort = Get-LoopbackPort
while ($dbPort -eq $ApiPort) { $dbPort = Get-LoopbackPort }

$envKeys = @('JAVA_HOME','MYSQL_PWD','DB_HOST','DB_PORT','DB_NAME','DB_USER','DB_PASSWORD','DB_SSL_MODE','CORS_ALLOWED_ORIGINS')
$previous = @{}
foreach ($key in $envKeys) { $previous[$key] = [Environment]::GetEnvironmentVariable($key, 'Process') }

$api = $null
$database = $null
try {
    $env:JAVA_HOME = $jdk
    $maven = Get-PortableToolDirectory 'apache-maven-*'
    & (Join-Path $maven 'bin/mvn.cmd') -B -f $pom "-Dattendance.build.directory=$run/build" package
    if ($LASTEXITCODE -ne 0) { throw 'API build failed.' }

    $env:MYSQL_PWD = [guid]::NewGuid().ToString('N')
    $appPassword = [guid]::NewGuid().ToString('N')
    & (Join-Path $bin 'mariadb-install-db.exe') "--datadir=$data" "--password=$env:MYSQL_PWD" "--port=$dbPort"
    if ($LASTEXITCODE -ne 0) { throw 'Test database initialization failed.' }

    $database = Start-Process (Join-Path $bin 'mariadbd.exe') -ArgumentList @(
        '--no-defaults', ('--datadir="{0}"' -f $data), '--bind-address=127.0.0.1',
        "--port=$dbPort", '--console'
    ) -WindowStyle Hidden -PassThru -RedirectStandardOutput "$run/db.out" -RedirectStandardError "$run/db.err"

    $client = Join-Path $bin 'mariadb.exe'
    $connection = @('--protocol=tcp', '--host=127.0.0.1', "--port=$dbPort", '--user=root')
    $dbReady = $false
    for ($attempt = 0; $attempt -lt 20 -and !$database.HasExited; $attempt++) {
        try {
            $socket = [System.Net.Sockets.TcpClient]::new('127.0.0.1', $dbPort)
            $socket.Dispose()
            $dbReady = $true
            break
        } catch { Start-Sleep -Seconds 1 }
    }
    if (!$dbReady) { throw 'The test database did not start.' }

    $schema = Get-Content -LiteralPath (Join-Path $project 'sql/schema.sql') -Raw
    $fixture = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'synthetic-attendance.sql') -Raw
    if ($Verify) {
        $fixture += @'

INSERT INTO AttendanceLogs (EmployeeCode, LogDateTime, Direction)
SELECT 'MANUAL-BULK', '2026-11-25 00:00:00', 'in' FROM seq_1_to_10001;
'@
    }
    @"
CREATE DATABASE TimeTrack;
USE TimeTrack;
$schema
$fixture
CREATE USER 'essl_test_reader'@'127.0.0.1' IDENTIFIED BY '$appPassword';
GRANT SELECT ON TimeTrack.AttendanceLogs TO 'essl_test_reader'@'127.0.0.1';
"@ | & $client @connection
    if ($LASTEXITCODE -ne 0) { throw 'Could not seed the synthetic attendance records.' }

    Remove-Item Env:MYSQL_PWD
    $env:DB_HOST = '127.0.0.1'
    $env:DB_PORT = "$dbPort"
    $env:DB_NAME = 'TimeTrack'
    $env:DB_USER = 'essl_test_reader'
    $env:DB_PASSWORD = $appPassword
    $env:DB_SSL_MODE = 'DISABLED'
    $env:CORS_ALLOWED_ORIGINS = ''

    $api = Start-Process $java -ArgumentList @(
        '-jar', ('"{0}"' -f $jar), '--spring.profiles.active=local-test',
        '--server.address=127.0.0.1', "--server.port=$ApiPort"
    ) -WindowStyle Hidden -PassThru -RedirectStandardOutput "$run/api.out" -RedirectStandardError "$run/api.err"
    $base = "http://127.0.0.1:$ApiPort/api/v1/attendance"
    $query = 'fromDate=2026-11-25&toDate=2026-11-25&employeeCode=MANUAL-001'
    $ready = $false
    for ($attempt = 0; $attempt -lt 25 -and !$api.HasExited; $attempt++) {
        try {
            $logs = Invoke-RestMethod -Uri "$base/logs?$query" -TimeoutSec 2
            if ($logs.totalElements -eq 2) { $ready = $true; break }
        } catch { Start-Sleep -Seconds 1 }
    }
    if (!$ready) { throw 'The API did not return the two expected test punches.' }

    if ($Verify) {
        $health = Invoke-RestMethod "http://127.0.0.1:$ApiPort/actuator/health/readiness"
        $summary = Invoke-RestMethod "$base/daily-summary?$query"
        $filters = Invoke-RestMethod "$base/filters"
        $csv = Invoke-WebRequest -UseBasicParsing "$base/logs/export?$query"
        $oversized = curl.exe -sS -o "$run/export-error.json" -w '%{http_code}' -H 'Accept: text/csv' "$base/logs/export?employeeCode=MANUAL-BULK"
        if ($LASTEXITCODE -ne 0 -or $oversized -ne '400') {
            throw 'Oversized export did not return HTTP 400.'
        }
        $exportError = Get-Content -LiteralPath "$run/export-error.json" -Raw | ConvertFrom-Json
        if ($health.status -ne 'UP' -or $summary.items[0].status -ne 'COMPLETE' -or
            $summary.items[0].workingMinutes -ne 510 -or $filters.devices -notcontains 'Test Annex' -or
            ($csv.Content -split 'MANUAL-001').Count -ne 5 -or $exportError.error -notmatch '10,000 rows' -or
            $csv.Headers['Cache-Control'] -notmatch 'no-store') {
            throw 'One or more attendance smoke checks failed.'
        }
        Write-Host 'Passed all four attendance endpoints, readiness, no-store headers, and the CSV row limit.'
        return
    }

    Write-Host 'Local attendance API is ready. Open these URLs in Chrome:'
    Write-Host "$base/logs?$query"
    Write-Host "$base/daily-summary?$query"
    Write-Host "$base/filters"
    Write-Host "$base/logs/export?$query"
    Write-Host "Logs: $run"
    Write-Host 'Press Enter in this PowerShell window to shut down the API and database.'
    $null = Read-Host
} catch {
    Write-Host "Test logs: $run"
    throw
} finally {
    if ($api -and !$api.HasExited) { Stop-Process -InputObject $api -ErrorAction SilentlyContinue }
    if ($database -and !$database.HasExited) { Stop-Process -InputObject $database -ErrorAction SilentlyContinue }
    foreach ($key in $envKeys) { [Environment]::SetEnvironmentVariable($key, $previous[$key], 'Process') }
}
