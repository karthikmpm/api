package com.company.attendance.repository;

import com.company.attendance.dto.AttendanceFilter;
import com.company.attendance.dto.AttendanceLogDto;
import com.company.attendance.dto.DailyAttendanceSummaryDto;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Fixed synthetic data for local API/Postman testing; never enabled in production. */
@Repository
@Profile("demo")
public class DemoAttendanceRepository implements AttendanceDataRepository {

    private static final List<AttendanceLogDto> DEMO_LOGS = createDemoLogs();

    @Override
    public List<AttendanceLogDto> findLogs(AttendanceFilter filter, int limit, long offset) {
        List<AttendanceLogDto> rows = filterLogs(filter);
        Comparator<AttendanceLogDto> order = logComparator(filter.getSortBy());
        if ("asc".equalsIgnoreCase(filter.getSortOrder())) {
            order = order.reversed();
        }
        rows.sort(order);
        int start = (int) Math.min(Math.max(0L, offset), rows.size());
        int end = (int) Math.min((long) start + limit, rows.size());
        return new ArrayList<>(rows.subList(start, end));
    }

    @Override
    public long countLogs(AttendanceFilter filter) {
        return filterLogs(filter).size();
    }

    @Override
    public List<DailyAttendanceSummaryDto> findDailySummary(AttendanceFilter filter, int limit, long offset) {
        Map<String, List<AttendanceLogDto>> groups = filterLogs(filter).stream()
                .collect(Collectors.groupingBy(
                        row -> row.getLogDateTime().toLocalDate() + "|" + row.getEmployeeCode(),
                        LinkedHashMap::new,
                        Collectors.toList()));
        List<DailyAttendanceSummaryDto> summaries = groups.values().stream()
                .map(DemoAttendanceRepository::summarize)
                .sorted(Comparator.comparing(DailyAttendanceSummaryDto::getAttendanceDate).reversed()
                        .thenComparing(DailyAttendanceSummaryDto::getEmployeeCode))
                .collect(Collectors.toCollection(ArrayList::new));
        int start = (int) Math.min(Math.max(0L, offset), summaries.size());
        int end = (int) Math.min((long) start + limit, summaries.size());
        return new ArrayList<>(summaries.subList(start, end));
    }

    @Override
    public long countDailySummary(AttendanceFilter filter) {
        return filterLogs(filter).stream()
                .map(row -> row.getLogDateTime().toLocalDate() + "|" + row.getEmployeeCode())
                .distinct()
                .count();
    }

    @Override
    public List<String> findDistinctDevices() {
        return DEMO_LOGS.stream().map(AttendanceLogDto::getDeviceName).distinct().sorted().toList();
    }

    @Override
    public List<String> findDistinctVerifyModes() {
        return DEMO_LOGS.stream().map(AttendanceLogDto::getVerifyMode).distinct().sorted().toList();
    }

    private static List<AttendanceLogDto> filterLogs(AttendanceFilter filter) {
        return DEMO_LOGS.stream()
                .filter(row -> filter.getFromDate() == null || !row.getLogDateTime().toLocalDate().isBefore(filter.getFromDate()))
                .filter(row -> filter.getToDate() == null || !row.getLogDateTime().toLocalDate().isAfter(filter.getToDate()))
                .filter(row -> matches(filter.getDevice(), row.getDeviceName()))
                .filter(row -> matches(filter.getVerifyMode(), row.getVerifyMode()))
                .filter(row -> matchesDirection(filter.getDirection(), row.getDirection()))
                .filter(row -> filter.getEmployeeCode() == null || filter.getEmployeeCode().isBlank()
                        || row.getEmployeeCode().toLowerCase(Locale.ROOT)
                                .contains(filter.getEmployeeCode().trim().toLowerCase(Locale.ROOT)))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private static boolean matches(String filter, String value) {
        return filter == null || filter.isBlank() || "all".equalsIgnoreCase(filter.trim())
                || filter.trim().equalsIgnoreCase(value);
    }

    private static boolean matchesDirection(String filter, String value) {
        if (filter == null || filter.isBlank() || "all".equalsIgnoreCase(filter.trim())) {
            return true;
        }
        String normalized = filter.trim().toLowerCase(Locale.ROOT)
                .replace("check-in", "in").replace("checkin", "in")
                .replace("check-out", "out").replace("checkout", "out");
        return normalized.equals(value);
    }

    private static Comparator<AttendanceLogDto> logComparator(String sortBy) {
        Comparator<AttendanceLogDto> comparator;
        if (sortBy != null && sortBy.equalsIgnoreCase("employeeCode")) {
            comparator = Comparator.comparing(AttendanceLogDto::getEmployeeCode);
        } else if (sortBy != null && (sortBy.equalsIgnoreCase("downloadDateTime")
                || sortBy.equalsIgnoreCase("downloadDate"))) {
            comparator = Comparator.comparing(AttendanceLogDto::getDownloadDateTime,
                    Comparator.nullsFirst(Comparator.naturalOrder()));
        } else if (sortBy != null && sortBy.equalsIgnoreCase("deviceName")) {
            comparator = Comparator.comparing(AttendanceLogDto::getDeviceName,
                    Comparator.nullsFirst(Comparator.naturalOrder()));
        } else {
            comparator = Comparator.comparing(AttendanceLogDto::getLogDateTime);
        }
        return comparator.thenComparing(AttendanceLogDto::getId);
    }

    private static DailyAttendanceSummaryDto summarize(List<AttendanceLogDto> rows) {
        LocalDate date = rows.get(0).getLogDateTime().toLocalDate();
        String employee = rows.get(0).getEmployeeCode();
        LocalDateTime firstIn = rows.stream().filter(row -> "in".equals(row.getDirection()))
                .map(AttendanceLogDto::getLogDateTime).min(Comparator.naturalOrder()).orElse(null);
        LocalDateTime lastOut = rows.stream().filter(row -> "out".equals(row.getDirection()))
                .map(AttendanceLogDto::getLogDateTime).max(Comparator.naturalOrder()).orElse(null);
        int punches = (int) rows.stream().map(AttendanceLogDto::getLogDateTime).distinct().count();
        long minutes = firstIn != null && lastOut != null && lastOut.isAfter(firstIn)
                ? Duration.between(firstIn, lastOut).toMinutes() : 0;

        DailyAttendanceSummaryDto summary = new DailyAttendanceSummaryDto();
        summary.setAttendanceDate(date);
        summary.setEmployeeCode(employee);
        summary.setUserName(employee);
        summary.setDeviceName(rows.stream().map(AttendanceLogDto::getDeviceName).max(String::compareTo).orElse(null));
        summary.setFirstIn(firstIn);
        summary.setLastOut(lastOut);
        summary.setFirstCheckIn(firstIn);
        summary.setLastCheckOut(lastOut);
        summary.setTotalPunches(punches);
        summary.setWorkingMinutes(minutes);
        summary.setWorkingHoursFormatted(String.format("%02dh %02dm", minutes / 60, minutes % 60));
        summary.setStatus(firstIn != null && lastOut != null && lastOut.isAfter(firstIn)
                ? "COMPLETE" : punches > 1 ? "INCOMPLETE" : "SINGLE_PUNCH");
        return summary;
    }

    private static List<AttendanceLogDto> createDemoLogs() {
        List<AttendanceLogDto> rows = new ArrayList<>();
        add(rows, 1, "MANUAL-001", "2026-11-25T09:00:00", "in", "Test Device", "VS_FACE");
        add(rows, 2, "MANUAL-001", "2026-11-25T17:30:00", "out", "Test Device", "VS_FP");
        add(rows, 3, "MANUAL-002", "2026-11-25T09:15:00", "in", "Test Device", "VS_FACE");
        add(rows, 4, "MANUAL-002", "2026-11-25T12:00:00", "in", "Test Device", "VS_FACE");
        add(rows, 5, "MANUAL-003", "2026-11-25T09:30:00", "in", "Test Device", "VS_FP");
        add(rows, 6, "MANUAL-001", "2026-11-26T00:00:00", "in", "Test Device", "VS_FACE");
        add(rows, 7, "MANUAL-004", "2026-11-25T08:45:00", "in", "Test Annex", "VS_FP");
        add(rows, 8, "MANUAL-004", "2026-11-25T16:15:00", "out", "Test Annex", "VS_FP");
        return List.copyOf(rows);
    }

    private static void add(List<AttendanceLogDto> rows, long id, String employee, String timestamp,
            String direction, String device, String verifyMode) {
        AttendanceLogDto row = new AttendanceLogDto();
        LocalDateTime logDateTime = LocalDateTime.parse(timestamp);
        row.setId(id);
        row.setEmployeeCode(employee);
        row.setUserName(employee);
        row.setLogDateTime(logDateTime);
        row.setDeviceName(device);
        row.setDirection(direction);
        row.setAttState("in".equals(direction) ? "Check-In" : "Check-Out");
        row.setVerifyMode(verifyMode);
        rows.add(row);
    }
}
