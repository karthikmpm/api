-- SQL Server schema for eSSL eTimeTrackLite Parallel Database Export.
-- Run this script in the target database (for example, TimeTrack).
-- Map the eSSL export to dbo.AttendanceLogs and do not map the identity id.

IF OBJECT_ID(N'dbo.AttendanceLogs', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.AttendanceLogs (
        id                BIGINT IDENTITY(1,1) NOT NULL,
        EmployeeCode      VARCHAR(50)           NOT NULL,
        EmpDeviceCode     VARCHAR(50)           NULL,
        LogDateTime       DATETIME2(0)           NOT NULL,
        LogDate           VARCHAR(32)           NULL,
        LogTime           VARCHAR(32)           NULL,
        DownloadDateTime  DATETIME2(0)           NULL,
        Direction         VARCHAR(20)           NULL,
        WorkCode          VARCHAR(50)           NULL,
        DeviceShortName   VARCHAR(100)          NULL,
        SerialNumber      VARCHAR(100)          NULL,
        VerificationMode  VARCHAR(50)           NULL,
        DeviceId          VARCHAR(50)           NULL,
        created_at        DATETIME2(0)           NOT NULL
            CONSTRAINT DF_AttendanceLogs_created_at DEFAULT SYSDATETIME(),
        CONSTRAINT PK_AttendanceLogs PRIMARY KEY (id)
    );
END;

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'idx_att_log_datetime' AND object_id = OBJECT_ID(N'dbo.AttendanceLogs'))
    CREATE INDEX idx_att_log_datetime ON dbo.AttendanceLogs (LogDateTime);

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'idx_att_download_datetime' AND object_id = OBJECT_ID(N'dbo.AttendanceLogs'))
    CREATE INDEX idx_att_download_datetime ON dbo.AttendanceLogs (DownloadDateTime);

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'idx_att_emp_log_datetime' AND object_id = OBJECT_ID(N'dbo.AttendanceLogs'))
    CREATE INDEX idx_att_emp_log_datetime ON dbo.AttendanceLogs (EmployeeCode, LogDateTime);

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'idx_att_device' AND object_id = OBJECT_ID(N'dbo.AttendanceLogs'))
    CREATE INDEX idx_att_device ON dbo.AttendanceLogs (DeviceShortName);

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'idx_att_verify_mode' AND object_id = OBJECT_ID(N'dbo.AttendanceLogs'))
    CREATE INDEX idx_att_verify_mode ON dbo.AttendanceLogs (VerificationMode);

-- ============================================================================
-- Optional: If your internal website already has an employees table, you can
-- join on employees.employee_code = AttendanceLogs.EmployeeCode to resolve
-- full employee names, departments, etc. (eSSL Parallel DB Export does not
-- export Employee Name directly).
-- ============================================================================
/*
CREATE TABLE dbo.employees (
    employee_code VARCHAR(50)  NOT NULL PRIMARY KEY,
    full_name     VARCHAR(150) NOT NULL,
    department    VARCHAR(100) NULL
);
*/
