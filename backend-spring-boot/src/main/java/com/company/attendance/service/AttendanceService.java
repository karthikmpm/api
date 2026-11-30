package com.company.attendance.service;

import com.company.attendance.dto.AttendanceFilter;
import com.company.attendance.dto.AttendanceLogDto;
import com.company.attendance.dto.DailyAttendanceSummaryDto;
import com.company.attendance.dto.FilterOptionsDto;
import com.company.attendance.dto.PageResponse;
import com.company.attendance.repository.AttendanceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Business logic for querying attendance logs, daily summaries, and CSV exports.
 */
@Service
public class AttendanceService {

    private static final int MAX_PAGE_SIZE = 500;
    private static final int MAX_EXPORT_ROWS = 10000;
    private static final ZoneId ATTENDANCE_ZONE = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter CSV_DT_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AttendanceRepository repository;

    public AttendanceService(AttendanceRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<AttendanceLogDto> getLogs(AttendanceFilter filter, int page, int size) {
        validateDateRange(filter);
        int safePage = Math.max(0, page);
        int safeSize = clampSize(size);
        long offset = (long) safePage * safeSize;

        List<AttendanceLogDto> items = repository.findLogs(filter, safeSize, offset);
        long total = repository.countLogs(filter);
        return new PageResponse<AttendanceLogDto>(items, safePage, safeSize, total);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<DailyAttendanceSummaryDto> getDailySummary(AttendanceFilter filter, int page, int size) {
        if (filter.getFromDate() == null && filter.getToDate() == null) {
            LocalDate today = LocalDate.now(ATTENDANCE_ZONE);
            filter.setFromDate(today);
            filter.setToDate(today);
        }
        validateDateRange(filter);

        int safePage = Math.max(0, page);
        int safeSize = clampSize(size);
        long offset = (long) safePage * safeSize;

        List<DailyAttendanceSummaryDto> items = repository.findDailySummary(filter, safeSize, offset);
        long total = repository.countDailySummary(filter);
        return new PageResponse<DailyAttendanceSummaryDto>(items, safePage, safeSize, total);
    }

    public FilterOptionsDto getFilterOptions() {
        return new FilterOptionsDto(
                repository.findDistinctDevices(),
                repository.findDistinctVerifyModes()
        );
    }

    public String exportLogsAsCsv(AttendanceFilter filter) {
        validateDateRange(filter);
        List<AttendanceLogDto> rows = repository.findLogs(filter, MAX_EXPORT_ROWS + 1, 0);
        if (rows.size() > MAX_EXPORT_ROWS) {
            throw new IllegalArgumentException("CSV export exceeds 10,000 rows. Narrow the date range or filters.");
        }

        StringBuilder csv = new StringBuilder();
        csv.append("Download Date,User Id,User Name,Log Date,Device Name,Serial No,Att State,Verify Mode,Work Code\n");
        for (AttendanceLogDto row : rows) {
            csv.append(csvCell(formatDateTime(row.getDownloadDateTime()))).append(',')
                    .append(csvCell(row.getEmployeeCode())).append(',')
                    .append(csvCell(row.getUserName())).append(',')
                    .append(csvCell(formatDateTime(row.getLogDateTime()))).append(',')
                    .append(csvCell(row.getDeviceName())).append(',')
                    .append(csvCell(row.getSerialNumber())).append(',')
                    .append(csvCell(row.getAttState())).append(',')
                    .append(csvCell(row.getVerifyMode())).append(',')
                    .append(csvCell(row.getWorkCode())).append('\n');
        }
        return csv.toString();
    }

    private static void validateDateRange(AttendanceFilter filter) {
        if (filter.getFromDate() != null && filter.getToDate() != null
                && filter.getFromDate().isAfter(filter.getToDate())) {
            throw new IllegalArgumentException("fromDate must not be after toDate");
        }
    }

    private static int clampSize(int size) {
        if (size <= 0) {
            return 50;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }

    private static String formatDateTime(LocalDateTime dt) {
        return dt != null ? CSV_DT_FORMATTER.format(dt) : "";
    }

    private static String csvCell(String value) {
        if (value == null) {
            return "\"\"";
        }
        String safe = value;
        if (!safe.isEmpty()) {
            char first = safe.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@'
                    || first == '\t' || first == '\r') {
                safe = "'" + safe;
            }
        }
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }
}
