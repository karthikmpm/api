# eSSL eTimeTrackLite Attendance API (Java + SQL Server + React.js)

This package gives your dev team everything needed to expose your **eSSL eTimeTrackLite** biometric/face attendance logs in your internal Java + React.js website using **Parallel Database Export** into Microsoft SQL Server.

---

## 1. Architecture Overview

```
Biometric Devices (Aventra)
        │
        ▼
eSSL eTimeTrackLite Server ──(Parallel Database Export)──▶ SQL Server (`dbo.AttendanceLogs` table)
                                                                  │
                                                                  ▼
                                                         Java REST API (`/api/v1/attendance/*`)
                                                                  │
                                                                  ▼
                                                        React.js Frontend (`AttendancePage.jsx`)
```

---

## 2. Step-by-Step eSSL Parallel Database Export Setup (For Admin)

Open **Database Settings → Parallel Database Export** in eTimeTrackLite to confirm the existing export destination and mappings. Configure it for the SQL Server instance that hosts the attendance database.

1. **Check** `Is Parallel Database Export`.
2. **Database Type**: Select **`MS SQL Server`**.
3. **Connection details**:
  - `Server Name/IP`: `<Your SQL Server IP or host>`
  - `Port`: `1433` unless your instance uses a different port
  - `Database Name`: `<Your SQL Server database>` (for example, `TimeTrack`)
  - `User Name` / `Password`: SQL Server login with `INSERT` permission on `dbo.AttendanceLogs`
4. **Table Name**: `AttendanceLogs` (the schema script creates it under `dbo`).
5. **Table Field Mapping** — keep your existing mappings and **add the 4 blank fields below** so your website matches all columns from the *Device Logs List* screen:

   | eSSL Field Label | Map To Column Name | Format / Value |
   |---|---|---|
   | `Employee Code=` | `EmployeeCode` | — |
   | `Log DateTime=` | `LogDateTime` | `yyyy-MM-dd HH:mm:ss` |
   | `Log Date=` | `LogDate` | `yyyy-MM-dd` *(recommended)* |
   | `Log Time=` | `LogTime` | `HH:mm:ss` *(recommended)* |
   | `Download DateTime=` | `DownloadDateTime` | `yyyy-MM-dd HH:mm:ss` *(currently blank — fill this)* |
   | `Direction=` | `Direction` | `IN` = `in`, `Out` = `out` |
   | `Work Code=` | `WorkCode` | — |
   | `Device Short Name=` | `DeviceShortName` | *(currently blank — fill this for `Device Name`)* |
   | `Serial Number=` | `SerialNumber` | *(currently blank — fill this for `Serial No`)* |
   | `Verification Mode=` | `VerificationMode` | *(currently blank — fill this for `VS_FACE` / `VS_FP`)* |

6. Click **Test Connection**, then **Save**, and click **Manual Export To Parallel DB** once to backfill existing logs.

Use an HTTPS admin URL or a secure server administration session when entering database credentials. The `localhost` value in the eSSL form refers to the eSSL server. Set the API's `DB_HOST` to the database address reachable from the machine running Spring Boot.

> **Note on `User Name`:** eTimeTrackLite's Parallel Database Export does not have a `User Name` field (only `Employee Code`). The Java API currently sets `userName = employeeCode` (matching your screenshot where both show `260805` / `AVNTBA260807`). If your internal DB already has an `employees` table with full names, your dev team can `LEFT JOIN employees e ON e.employee_code = a.EmployeeCode` in `AttendanceRepository.java`.

---

## 3. SQL Server Setup

Select the target database in SQL Server Management Studio (SSMS) and run [`sql/schema.sql`](sql/schema.sql). It creates `dbo.AttendanceLogs` and its indexes. Then, if needed, load the sample rows from [`testing/synthetic-attendance.sql`](testing/synthetic-attendance.sql). The API database login needs `SELECT` permission; use a separate login for eSSL with `INSERT` permission. Do not map the identity `id` or `created_at` columns in the eSSL exporter.

### Run the standalone API locally

From the repository root, run this in PowerShell:

```powershell
.\testing\start-local-test.ps1
```

If you do not have SQL Server access yet and only need to exercise the API routes in Postman, run `./testing/start-local-test.ps1 -Demo`. This binds only to `127.0.0.1:8080`, uses fixed synthetic records, needs no database credentials, and requires no token. Stop it with Enter in that PowerShell window. **Demo mode is for local API-contract testing only; it is not the SQL Server API and must never be deployed.** Use the documented SQL Server setup for real integration testing.

The launcher builds the API and connects to an existing loopback SQL Server database. Before running it, apply the schema and sample data, then set `DB_HOST=127.0.0.1`, `DB_NAME`, `DB_USER`, and `DB_PASSWORD` in the PowerShell session. `DB_PORT` defaults to `1433`; the local launcher defaults to trusting the local SQL Server certificate. Keep the PowerShell window open while testing. Press Enter to stop the API. Use `-ApiPort 8081` if port 8080 is occupied.

If you only need to generate the JAR and do not have SQL Server credentials ready yet, run `./testing/start-local-test.ps1 -BuildOnly`. To launch interactively, run the script without `-BuildOnly`; it prompts for missing connection settings and masks the password input.

The launcher uses portable JDK 17 and Apache Maven tools under `%TEMP%\essl-api-tools`. On another Windows machine, extract a Windows x64 JDK 17 and Apache Maven into a tools directory, keeping their top-level `jdk-17*` and `apache-maven-*` folders. Pass the directory with `-ToolsDirectory`. The launcher builds the current source in a separate temporary directory.

Run `./testing/start-local-test.ps1 -Verify` to smoke-test the endpoints, SQL Server readiness, and no-store header. This mode exits and stops the API after the checks; it does not stop SQL Server.

For employee `MANUAL-001` on 25 November 2026, expect two raw logs, a `COMPLETE` summary with 510 working minutes, and two data rows in the CSV. The filters return `Test Annex`, `Test Device`, `VS_FACE`, and `VS_FP`. The fixture also includes an employee with two check-ins, one with a single punch, and employee `MANUAL-004` with a 450-minute shift at `Test Annex`.

### Use an existing local test database

Use Java 17 and Maven. Create a test database in SQL Server, apply the schema above, and insert synthetic punches with `in` and `out` directions. The API database account only needs `SELECT` on `dbo.AttendanceLogs`. Give the eSSL exporter its own account with insert permission.

In PowerShell, set the connection details and start the application. The local-test profile only permits the API and SQL Server to use loopback addresses. For a local development certificate, set `DB_TRUST_SERVER_CERTIFICATE=true`; do not use that setting in production.

```powershell
$env:DB_HOST = '127.0.0.1'
$env:DB_PORT = '1433'
$env:DB_NAME = 'TimeTrack'
$env:DB_USER = 'essl_app'
$env:DB_PASSWORD = (Get-Credential -UserName $env:DB_USER -Message 'Test database credentials').GetNetworkCredential().Password
$env:DB_ENCRYPT = 'true'
$env:DB_TRUST_SERVER_CERTIFICATE = 'true'
mvn -f backend-spring-boot/pom.xml spring-boot:run "-Dspring-boot.run.profiles=local-test"
```

In Chrome, open `http://127.0.0.1:8080/api/v1/attendance/logs`, `/daily-summary`, `/filters`, and `/logs/export` under the same base path. For the daily summary, supply `fromDate` and `toDate` for the synthetic punches.

The `local-test` profile allows anonymous requests for synthetic testing and requires the API and database to use loopback addresses. For a separate local React origin, set `CORS_ALLOWED_ORIGINS` to a comma-separated list of exact origins, such as `http://localhost:3000,http://localhost:5173`. The default supports same-origin requests.

### Production configuration

- Run without the `local-test` profile. Set `ATTENDANCE_JWT_ISSUER` to the HTTPS issuer URL and `ATTENDANCE_JWT_AUDIENCE` to this API's token audience. Every attendance endpoint requires a signed bearer token with the `attendance.read` scope.
- Serve the API over HTTPS through an authenticated reverse proxy or gateway; do not expose the application port directly to the public internet. If the proxy runs separately, set `SERVER_ADDRESS=0.0.0.0` and restrict inbound access to the proxy/network using host and cloud firewalls. The default bind address remains loopback. Configure the gateway to authenticate users and forward a scoped bearer token. Scope assignment controls access to attendance records and CSVs.
- Set `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, and `DB_PASSWORD` for a dedicated read-only SQL Server account. Inject the password from your deployment secret manager rather than committing it to source, shell history, or a checked-in environment file. Keep `DB_ENCRYPT=true` and `DB_TRUST_SERVER_CERTIFICATE=false`; the JVM must trust the SQL Server certificate and its hostname must match `DB_HOST`.
- Set `CORS_ALLOWED_ORIGINS` only when the browser frontend is hosted on another origin. Use exact HTTPS origins; leave it empty for a same-origin gateway. Attendance responses include `Cache-Control: no-store`; pagination accepts `page >= 0` and `size` from 1 through 500.
- The sample React API client supports a host application's OAuth/OIDC token SDK via `configureAttendanceTokenProvider(async () => token)`. Register a provider that returns the current short-lived access token; do not put client secrets or long-lived tokens in browser code or local storage.
- Run the generated JAR with the production environment and no `local-test` profile. Configure the service manager/container for restart-on-failure, resource limits, log rotation, and graceful termination. Do not enable remote actuator endpoints beyond the health probes listed below.
- Use `/actuator/health/liveness` for the process probe and `/actuator/health/readiness` for database connectivity. Monitor the age of the last exported punch separately. Connectivity probes cannot detect a stalled eSSL export.

**Before production release:** run the SQL schema against the actual target SQL Server version, verify eSSL can insert using its separate exporter login, verify the API read-only login can only read the attendance table, exercise all endpoints with a real issuer token that has the correct issuer/audience/scope, and test certificate validation through the real deployment network path. A successful Maven build alone is not a production integration test.

---

## 4. REST API Contract (`/api/v1/attendance`)

Production endpoints use HTTPS and require a bearer token with the `attendance.read` scope. The token must be issued by the configured issuer and include the configured audience. All routes below use HTTP `GET`.

### A. Raw Device Logs (matches *Device Logs List* screen)
`GET /api/v1/attendance/logs`

Query parameters (all optional):
- `fromDate` (`YYYY-MM-DD`, e.g. `2026-11-25`)
- `toDate` (`YYYY-MM-DD`, e.g. `2026-11-25`)
- `device` (e.g. `Aventra`, or omit / `All`)
- `verifyMode` (e.g. `VS_FACE`, `VS_FP`, or omit / `All`)
- `direction` (`in`, `out`, `Check-In`, `Check-Out`)
- `employeeCode` (partial search, e.g. `AVNTBA`)
- `sortBy` (`logDateTime` | `downloadDateTime` | `employeeCode` | `deviceName`, default `logDateTime`)
- `sortOrder` (`desc` | `asc`, default `desc`)
- `page` (0-based, default `0`)
- `size` (default `100`, max `500`)

Sample response:
```json
{
  "items": [
    {
      "id": 101,
      "downloadDateTime": "2026-11-25T13:57:56",
      "employeeCode": "260805",
      "userName": "260805",
      "logDateTime": "2026-11-25T13:57:53",
      "deviceName": "Aventra",
      "serialNumber": "NES1255300253",
      "attState": "Check-In",
      "direction": "in",
      "verifyMode": "VS_FACE",
      "workCode": "0",
      "deviceId": null
    }
  ],
  "page": 0,
  "size": 100,
  "totalElements": 1,
  "totalPages": 1
}
```

### B. Daily Attendance Summary (First In, Last Out, Working Hours)
`GET /api/v1/attendance/daily-summary`

Query parameters: `fromDate`, `toDate` (both default to today if omitted), `device`, `employeeCode`, `page`, `size`.

The default date uses Asia/Kolkata. Working minutes span the first check-in and last check-out of the same day when check-out follows check-in. Status is `COMPLETE` for that pair, `SINGLE_PUNCH` for one distinct punch time, and `INCOMPLETE` for multiple distinct punch times without a valid pair.

Sample response:
```json
{
  "items": [
    {
      "attendanceDate": "2026-11-25",
      "employeeCode": "AVNTBA260806",
      "userName": "AVNTBA260806",
      "deviceName": "Aventra",
      "firstIn": "2026-11-25T09:15:10",
      "lastOut": "2026-11-25T18:02:41",
      "firstCheckIn": "2026-11-25T09:15:10",
      "lastCheckOut": "2026-11-25T18:02:41",
      "totalPunches": 2,
      "workingMinutes": 527,
      "workingHoursFormatted": "08h 47m",
      "status": "COMPLETE"
    }
  ],
  "page": 0,
  "size": 50,
  "totalElements": 1,
  "totalPages": 1
}
```

### C. Filter Dropdown Options
`GET /api/v1/attendance/filters`
```json
{
  "devices": ["Aventra"],
  "verifyModes": ["VS_FACE", "VS_FP"]
}
```

### D. CSV Export (matches *Export* button)

Exports are limited to 10,000 matching rows. Larger requests return HTTP 400 with an error asking the user to narrow the date range or filters.
`GET /api/v1/attendance/logs/export` — Accepts the same filter params as `/logs` and downloads `attendance-logs.csv`.

---

## 5. Integrating Into Your Existing Java Backend

- **Spring Boot:** The standalone project uses Spring Boot 4 and Java 17. To integrate the attendance classes into an existing Spring application, use its existing JDBC, authentication, and CORS configuration.
- **Security:** If your internal site uses Spring Security / JWT / session auth, place `/api/v1/attendance/**` behind your existing authenticated route rules.
- **Other Java frameworks (JAX-RS / Quarkus / Servlets):** Use the parameterized SQL Server queries from [`sql/queries.sql`](sql/queries.sql) and follow the JSON contract above.

## 6. Integrating Into Your React.js Frontend

Copy [`frontend-react/attendanceApi.js`](frontend-react/attendanceApi.js) and [`frontend-react/AttendancePage.jsx`](frontend-react/AttendancePage.jsx) into your React app and wire it into your router/sidebar.
