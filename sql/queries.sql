-- ============================================================================
-- Reference SQL Queries (MySQL 8+ / MariaDB 10.3+)
-- Use these directly if your Java backend uses JDBC / MyBatis / JPA Native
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
        WHEN LOWER(TRIM(Direction)) = 'in'  THEN 'Check-In'
        WHEN LOWER(TRIM(Direction)) = 'out' THEN 'Check-Out'
        ELSE COALESCE(NULLIF(TRIM(Direction), ''), 'Unknown')
    END              AS attState,
    VerificationMode AS verifyMode,
    WorkCode         AS workCode,
    DeviceId         AS deviceId
FROM AttendanceLogs
WHERE (:fromDateTime IS NULL OR LogDateTime >= :fromDateTime)
  AND (:toDateTime   IS NULL OR LogDateTime <  :toDateTime)
  AND (:device       IS NULL OR DeviceShortName = :device)
  AND (:verifyMode   IS NULL OR VerificationMode = :verifyMode)
  AND (:direction    IS NULL OR LOWER(TRIM(Direction)) = LOWER(:direction))
  AND (:employeeCode IS NULL OR EmployeeCode LIKE CONCAT('%', :employeeCode, '%'))
ORDER BY LogDateTime DESC, id DESC
LIMIT :limit OFFSET :offset;


-- 2. Daily Attendance Summary (First In, Last Out, Working Hours per Employee per Day)
WITH daily_punches AS (
    SELECT
        DATE(LogDateTime) AS attendanceDate,
        EmployeeCode AS employeeCode,
        MAX(DeviceShortName) AS deviceName,
        MIN(CASE WHEN LOWER(TRIM(Direction)) = 'in' THEN LogDateTime END) AS firstIn,
        MAX(CASE WHEN LOWER(TRIM(Direction)) = 'out' THEN LogDateTime END) AS lastOut,
        COUNT(DISTINCT LogDateTime) AS totalPunches
    FROM AttendanceLogs
    WHERE (:fromDateTime IS NULL OR LogDateTime >= :fromDateTime)
      AND (:toDateTime IS NULL OR LogDateTime < :toDateTime)
      AND (:device IS NULL OR DeviceShortName = :device)
      AND (:employeeCode IS NULL OR EmployeeCode LIKE CONCAT('%', :employeeCode, '%'))
    GROUP BY DATE(LogDateTime), EmployeeCode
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
        WHEN lastOut > firstIn THEN TIMESTAMPDIFF(MINUTE, firstIn, lastOut)
        ELSE 0
    END AS workingMinutes
FROM daily_punches
ORDER BY attendanceDate DESC, EmployeeCode ASC
LIMIT :limit OFFSET :offset;


-- 3. Filter Dropdown Options (Devices & Verify Modes)
SELECT DISTINCT DeviceShortName
FROM AttendanceLogs
WHERE DeviceShortName IS NOT NULL AND TRIM(DeviceShortName) <> ''
ORDER BY DeviceShortName ASC;

SELECT DISTINCT VerificationMode
FROM AttendanceLogs
WHERE VerificationMode IS NOT NULL AND TRIM(VerificationMode) <> ''
ORDER BY VerificationMode ASC;
