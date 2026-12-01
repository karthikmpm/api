-- ============================================================================
-- Reference SQL Server queries.
-- The :parameter syntax is for Spring/JDBC named parameters; replace with
-- your driver's parameter syntax when running these directly in SSMS.
-- ============================================================================

-- 1. Raw Device Logs (with optional filters, sorting, and pagination)
SELECT
    id,
    DownloadDateTime AS downloadDateTime,
    EmployeeCode     AS employeeCode,
    EmployeeCode     AS userName,
    LogDateTime      AS logDateTime,
    DeviceShortName  AS deviceName,
    SerialNumber     AS serialNumber,
    Direction        AS direction,
    CASE
        WHEN LOWER(LTRIM(RTRIM(Direction))) = 'in'  THEN 'Check-In'
        WHEN LOWER(LTRIM(RTRIM(Direction))) = 'out' THEN 'Check-Out'
        ELSE COALESCE(NULLIF(LTRIM(RTRIM(Direction)), ''), 'Unknown')
    END              AS attState,
    VerificationMode AS verifyMode,
    WorkCode         AS workCode,
    DeviceId         AS deviceId
FROM dbo.AttendanceLogs
WHERE (:fromDateTime IS NULL OR LogDateTime >= :fromDateTime)
  AND (:toDateTime   IS NULL OR LogDateTime <  :toDateTime)
  AND (:device       IS NULL OR DeviceShortName = :device)
  AND (:verifyMode   IS NULL OR VerificationMode = :verifyMode)
    AND (:direction    IS NULL OR LOWER(LTRIM(RTRIM(Direction))) = LOWER(:direction))
    AND (:employeeCode IS NULL OR EmployeeCode LIKE '%' + :employeeCode + '%')
ORDER BY LogDateTime DESC, id DESC
OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY;


-- 2. Daily Attendance Summary (First In, Last Out, Working Hours per Employee per Day)
WITH daily_punches AS (
    SELECT
        CONVERT(date, LogDateTime) AS attendanceDate,
        EmployeeCode AS employeeCode,
        MAX(DeviceShortName) AS deviceName,
        MIN(CASE WHEN LOWER(LTRIM(RTRIM(Direction))) = 'in' THEN LogDateTime END) AS firstIn,
        MAX(CASE WHEN LOWER(LTRIM(RTRIM(Direction))) = 'out' THEN LogDateTime END) AS lastOut,
        COUNT(DISTINCT LogDateTime) AS totalPunches
    FROM dbo.AttendanceLogs
    WHERE (:fromDateTime IS NULL OR LogDateTime >= :fromDateTime)
      AND (:toDateTime IS NULL OR LogDateTime < :toDateTime)
      AND (:device IS NULL OR DeviceShortName = :device)
            AND (:employeeCode IS NULL OR EmployeeCode LIKE '%' + :employeeCode + '%')
        GROUP BY CONVERT(date, LogDateTime), EmployeeCode
)
SELECT
    attendanceDate,
    employeeCode,
    employeeCode AS userName,
    deviceName,
    firstIn,
    lastOut,
    firstIn AS firstCheckIn,
    lastOut AS lastCheckOut,
    totalPunches,
    CASE
        WHEN lastOut > firstIn THEN DATEDIFF(SECOND, firstIn, lastOut) / 60
        ELSE 0
    END AS workingMinutes
FROM daily_punches
ORDER BY attendanceDate DESC, EmployeeCode ASC
OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY;


-- 3. Filter Dropdown Options (Devices & Verify Modes)
SELECT DISTINCT DeviceShortName
FROM dbo.AttendanceLogs
WHERE DeviceShortName IS NOT NULL AND LTRIM(RTRIM(DeviceShortName)) <> ''
ORDER BY DeviceShortName ASC;

SELECT DISTINCT VerificationMode
FROM dbo.AttendanceLogs
WHERE VerificationMode IS NOT NULL AND LTRIM(RTRIM(VerificationMode)) <> ''
ORDER BY VerificationMode ASC;
