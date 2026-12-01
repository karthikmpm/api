INSERT INTO AttendanceLogs
    (EmployeeCode, LogDateTime, Direction, DeviceShortName, VerificationMode)
VALUES
    ('MANUAL-001', '2026-11-25T09:00:00', 'in',  'Test Device', 'VS_FACE'),
    ('MANUAL-001', '2026-11-25T17:30:00', 'out', 'Test Device', 'VS_FP'),
    ('MANUAL-002', '2026-11-25T09:15:00', 'in',  'Test Device', 'VS_FACE'),
    ('MANUAL-002', '2026-11-25T12:00:00', 'in',  'Test Device', 'VS_FACE'),
    ('MANUAL-003', '2026-11-25T09:30:00', 'in',  'Test Device', 'VS_FP'),
    ('MANUAL-001', '2026-11-26T00:00:00', 'in',  'Test Device', 'VS_FACE'),
    ('MANUAL-004', '2026-11-25T08:45:00', 'in',  'Test Annex',  'VS_FP'),
    ('MANUAL-004', '2026-11-25T16:15:00', 'out', 'Test Annex',  'VS_FP');
