package com.company.attendance.repository;

import com.company.attendance.dto.AttendanceFilter;
import com.company.attendance.dto.AttendanceLogDto;
import com.company.attendance.dto.DailyAttendanceSummaryDto;

import java.util.List;

/** Data access abstraction with SQL Server and demo-profile implementations. */
public interface AttendanceDataRepository {

    List<AttendanceLogDto> findLogs(AttendanceFilter filter, int limit, long offset);

    long countLogs(AttendanceFilter filter);

    List<DailyAttendanceSummaryDto> findDailySummary(AttendanceFilter filter, int limit, long offset);

    long countDailySummary(AttendanceFilter filter);

    List<String> findDistinctDevices();

    List<String> findDistinctVerifyModes();
}