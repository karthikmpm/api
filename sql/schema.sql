-- ============================================================================
-- MySQL / MariaDB Schema for eSSL eTimeTrackLite Parallel Database Export
-- ============================================================================
-- Matches the "Parallel Database Export" configuration in eTimeTrackLite:
--   Table Name: AttendanceLogs
--
-- IMPORTANT (Linux MySQL):
--   Table names on Linux MySQL are case-sensitive by default. Keep the exact
--   casing "AttendanceLogs" in both this DDL and the eTimeTrackLite UI.
-- ============================================================================

CREATE TABLE IF NOT EXISTS AttendanceLogs (
    id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    EmployeeCode      VARCHAR(50)     NOT NULL,
    EmpDeviceCode     VARCHAR(50)     NULL,
    LogDateTime       DATETIME        NOT NULL,
    LogDate           VARCHAR(32)     NULL,
    LogTime           VARCHAR(32)     NULL,
    DownloadDateTime  DATETIME        NULL,
    Direction         VARCHAR(20)     NULL,
    WorkCode          VARCHAR(50)     NULL,
    DeviceShortName   VARCHAR(100)    NULL,
    SerialNumber      VARCHAR(100)    NULL,
    VerificationMode  VARCHAR(50)     NULL,
    DeviceId          VARCHAR(50)     NULL,
    created_at        TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    INDEX idx_att_log_datetime (LogDateTime),
    INDEX idx_att_download_datetime (DownloadDateTime),
    INDEX idx_att_emp_log_datetime (EmployeeCode, LogDateTime),
    INDEX idx_att_device (DeviceShortName),
    INDEX idx_att_verify_mode (VerificationMode)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================================
-- Optional: If your internal website already has an employees table, you can
-- join on employees.employee_code = AttendanceLogs.EmployeeCode to resolve
-- full employee names, departments, etc. (eSSL Parallel DB Export does not
-- export Employee Name directly).
-- ============================================================================
/*
CREATE TABLE IF NOT EXISTS employees (
    employee_code VARCHAR(50)  NOT NULL PRIMARY KEY,
    full_name     VARCHAR(150) NOT NULL,
    department    VARCHAR(100) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
*/
