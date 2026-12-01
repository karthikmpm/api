package com.company.attendance.repository;

import com.company.attendance.dto.AttendanceFilter;
import com.company.attendance.dto.AttendanceLogDto;
import com.company.attendance.dto.DailyAttendanceSummaryDto;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.context.annotation.Profile;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * JDBC repository querying the SQL Server AttendanceLogs table populated by
 * eSSL eTimeTrackLite Parallel Database Export.
 */
@Repository
@Profile("!demo")
public class AttendanceRepository implements AttendanceDataRepository {

    private static final Map<String, String> SORT_COLUMNS;

    static {
        Map<String, String> columns = new HashMap<String, String>();
        columns.put("downloaddatetime", "DownloadDateTime");
        columns.put("downloaddate", "DownloadDateTime");
        columns.put("logdatetime", "LogDateTime");
        columns.put("logdate", "LogDateTime");
        columns.put("employeecode", "EmployeeCode");
        columns.put("userid", "EmployeeCode");
        columns.put("devicename", "DeviceShortName");
        SORT_COLUMNS = Collections.unmodifiableMap(columns);
    }

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public AttendanceRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<AttendanceLogDto> findLogs(AttendanceFilter filter, int limit, long offset) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String where = buildWhereClause(filter, params);
        String orderBy = resolveOrderBy(filter.getSortBy(), filter.getSortOrder());

        params.addValue("limit", limit);
        params.addValue("offset", offset);

        String sql = "SELECT id, DownloadDateTime, EmployeeCode, LogDateTime, "
                + "DeviceShortName, SerialNumber, Direction, VerificationMode, WorkCode, DeviceId "
                + "FROM dbo.AttendanceLogs "
                + where
                + " ORDER BY " + orderBy
                + " OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";

        return jdbcTemplate.query(sql, params, new AttendanceLogRowMapper());
    }

    public long countLogs(AttendanceFilter filter) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String where = buildWhereClause(filter, params);
        String sql = "SELECT COUNT(*) FROM dbo.AttendanceLogs " + where;
        Long count = jdbcTemplate.queryForObject(sql, params, Long.class);
        return count != null ? count : 0L;
    }

    public List<DailyAttendanceSummaryDto> findDailySummary(AttendanceFilter filter, int limit, long offset) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String where = buildWhereClause(filter, params);

        params.addValue("limit", limit);
        params.addValue("offset", offset);

        String normalizedDirection = "LOWER(LTRIM(RTRIM(Direction)))";
        String firstIn = "MIN(CASE WHEN " + normalizedDirection + " = 'in' THEN LogDateTime END)";
        String lastOut = "MAX(CASE WHEN " + normalizedDirection + " = 'out' THEN LogDateTime END)";
        String sql = "SELECT "
            + "CONVERT(date, LogDateTime) AS attendanceDate, "
                + "EmployeeCode AS employeeCode, "
                + "MAX(DeviceShortName) AS deviceName, "
                + firstIn + " AS firstIn, "
                + lastOut + " AS lastOut, "
                + "COUNT(DISTINCT LogDateTime) AS totalPunches, "
                + "CASE WHEN " + lastOut + " > " + firstIn
                + "     THEN DATEDIFF(SECOND, " + firstIn + ", " + lastOut + ") / 60 "
                + "     ELSE 0 END AS workingMinutes "
                + "FROM dbo.AttendanceLogs "
                + where
                + " GROUP BY CONVERT(date, LogDateTime), EmployeeCode "
                + " ORDER BY attendanceDate DESC, EmployeeCode ASC "
                + " OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";

        return jdbcTemplate.query(sql, params, new DailySummaryRowMapper());
    }

    public long countDailySummary(AttendanceFilter filter) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String where = buildWhereClause(filter, params);
        String sql = "SELECT COUNT(*) FROM ("
                + "SELECT 1 FROM dbo.AttendanceLogs " + where
                + " GROUP BY CONVERT(date, LogDateTime), EmployeeCode"
                + ") summary_rows";
        Long count = jdbcTemplate.queryForObject(sql, params, Long.class);
        return count != null ? count : 0L;
    }

    public List<String> findDistinctDevices() {
        String sql = "SELECT DISTINCT DeviceShortName FROM dbo.AttendanceLogs "
                + "WHERE DeviceShortName IS NOT NULL AND LTRIM(RTRIM(DeviceShortName)) <> '' "
                + "ORDER BY DeviceShortName ASC";
        return jdbcTemplate.queryForList(sql, new MapSqlParameterSource(), String.class);
    }

    public List<String> findDistinctVerifyModes() {
        String sql = "SELECT DISTINCT VerificationMode FROM dbo.AttendanceLogs "
                + "WHERE VerificationMode IS NOT NULL AND LTRIM(RTRIM(VerificationMode)) <> '' "
                + "ORDER BY VerificationMode ASC";
        return jdbcTemplate.queryForList(sql, new MapSqlParameterSource(), String.class);
    }

    private String buildWhereClause(AttendanceFilter filter, MapSqlParameterSource params) {
        StringBuilder where = new StringBuilder("WHERE 1=1");

        if (filter.getFromDate() != null) {
            where.append(" AND LogDateTime >= :fromDateTime");
            params.addValue("fromDateTime", filter.getFromDate().atStartOfDay());
        }
        if (filter.getToDate() != null) {
            where.append(" AND LogDateTime < :toDateTime");
            params.addValue("toDateTime", filter.getToDate().plusDays(1).atStartOfDay());
        }
        if (hasValue(filter.getDevice())) {
            where.append(" AND DeviceShortName = :device");
            params.addValue("device", filter.getDevice().trim());
        }
        if (hasValue(filter.getVerifyMode())) {
            where.append(" AND VerificationMode = :verifyMode");
            params.addValue("verifyMode", filter.getVerifyMode().trim());
        }
        if (hasValue(filter.getDirection())) {
            where.append(" AND LOWER(LTRIM(RTRIM(Direction))) = :direction");
            params.addValue("direction", normalizeDirectionFilter(filter.getDirection()));
        }
        if (filter.getEmployeeCode() != null && !filter.getEmployeeCode().trim().isEmpty()) {
            where.append(" AND EmployeeCode LIKE :employeeCode ESCAPE '|'");
            params.addValue("employeeCode", "%" + escapeLike(filter.getEmployeeCode().trim()) + "%");
        }

        return where.toString();
    }

    private String resolveOrderBy(String sortBy, String sortOrder) {
        String key = sortBy == null ? "" : sortBy.trim().toLowerCase(Locale.ROOT);
        String column = SORT_COLUMNS.getOrDefault(key, "LogDateTime");
        String dir = "asc".equalsIgnoreCase(sortOrder) ? "ASC" : "DESC";
        return column + " " + dir + ", id " + dir;
    }

    private static boolean hasValue(String value) {
        if (value == null) {
            return false;
        }
        String trimmed = value.trim();
        return !trimmed.isEmpty() && !"all".equalsIgnoreCase(trimmed);
    }

    private static String normalizeDirectionFilter(String direction) {
        String normalized = direction.trim().toLowerCase(Locale.ROOT);
        if ("check-in".equals(normalized) || "checkin".equals(normalized)) {
            return "in";
        }
        if ("check-out".equals(normalized) || "checkout".equals(normalized)) {
            return "out";
        }
        return normalized;
    }

    private static String toAttState(String direction) {
        if (direction == null || direction.trim().isEmpty()) {
            return "Unknown";
        }
        String trimmed = direction.trim().toLowerCase(Locale.ROOT);
        if ("in".equals(trimmed)) {
            return "Check-In";
        }
        if ("out".equals(trimmed)) {
            return "Check-Out";
        }
        return direction.trim();
    }

    private static String escapeLike(String input) {
        return input.replace("|", "||").replace("%", "|%").replace("_", "|_");
    }

    private static String formatMinutes(long minutes) {
        if (minutes <= 0) {
            return "00h 00m";
        }
        long hours = minutes / 60;
        long mins = minutes % 60;
        return String.format("%02dh %02dm", hours, mins);
    }

    private static final class AttendanceLogRowMapper implements RowMapper<AttendanceLogDto> {
        @Override
        public AttendanceLogDto mapRow(ResultSet rs, int rowNum) throws SQLException {
            AttendanceLogDto dto = new AttendanceLogDto();
            dto.setId(rs.getLong("id"));
            dto.setDownloadDateTime(rs.getObject("DownloadDateTime", LocalDateTime.class));
            String empCode = rs.getString("EmployeeCode");
            dto.setEmployeeCode(empCode);
            dto.setUserName(empCode);
            dto.setLogDateTime(rs.getObject("LogDateTime", LocalDateTime.class));
            dto.setDeviceName(rs.getString("DeviceShortName"));
            dto.setSerialNumber(rs.getString("SerialNumber"));
            String direction = rs.getString("Direction");
            dto.setDirection(direction);
            dto.setAttState(toAttState(direction));
            dto.setVerifyMode(rs.getString("VerificationMode"));
            dto.setWorkCode(rs.getString("WorkCode"));
            dto.setDeviceId(rs.getString("DeviceId"));
            return dto;
        }
    }

    private static final class DailySummaryRowMapper implements RowMapper<DailyAttendanceSummaryDto> {
        @Override
        public DailyAttendanceSummaryDto mapRow(ResultSet rs, int rowNum) throws SQLException {
            DailyAttendanceSummaryDto dto = new DailyAttendanceSummaryDto();
            dto.setAttendanceDate(rs.getObject("attendanceDate", LocalDate.class));
            String empCode = rs.getString("employeeCode");
            dto.setEmployeeCode(empCode);
            dto.setUserName(empCode);
            dto.setDeviceName(rs.getString("deviceName"));
            LocalDateTime firstIn = rs.getObject("firstIn", LocalDateTime.class);
            LocalDateTime lastOut = rs.getObject("lastOut", LocalDateTime.class);
            dto.setFirstIn(firstIn);
            dto.setLastOut(lastOut);
            dto.setFirstCheckIn(firstIn);
            dto.setLastCheckOut(lastOut);
            int punches = rs.getInt("totalPunches");
            dto.setTotalPunches(punches);
            long minutes = rs.getLong("workingMinutes");
            dto.setWorkingMinutes(minutes);
            dto.setWorkingHoursFormatted(formatMinutes(minutes));
            if (firstIn != null && lastOut != null && lastOut.isAfter(firstIn)) {
                dto.setStatus("COMPLETE");
            } else {
                dto.setStatus(punches > 1 ? "INCOMPLETE" : "SINGLE_PUNCH");
            }
            return dto;
        }
    }
}
