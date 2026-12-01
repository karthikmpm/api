package com.company.attendance.controller;

import com.company.attendance.dto.AttendanceFilter;
import com.company.attendance.dto.AttendanceLogDto;
import com.company.attendance.dto.DailyAttendanceSummaryDto;
import com.company.attendance.dto.FilterOptionsDto;
import com.company.attendance.dto.PageResponse;
import com.company.attendance.service.AttendanceService;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Map;

/**
 * REST API endpoints for the React.js attendance sheet.
 */
@RestController
@RequestMapping("/api/v1/attendance")
public class AttendanceController {

        private static final Logger LOGGER = LoggerFactory.getLogger(AttendanceController.class);

    private final AttendanceService service;

    public AttendanceController(AttendanceService service) {
        this.service = service;
    }

    @GetMapping("/logs")
    public PageResponse<AttendanceLogDto> getLogs(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String device,
            @RequestParam(required = false) String verifyMode,
            @RequestParam(required = false) String direction,
            @RequestParam(required = false) String employeeCode,
            @RequestParam(defaultValue = "logDateTime") String sortBy,
            @RequestParam(defaultValue = "desc") String sortOrder,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size
    ) {
        AttendanceFilter filter = buildFilter(
                fromDate, toDate, device, verifyMode, direction, employeeCode, sortBy, sortOrder
        );
        return service.getLogs(filter, page, size);
    }

    @GetMapping("/daily-summary")
    public PageResponse<DailyAttendanceSummaryDto> getDailySummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String device,
            @RequestParam(required = false) String employeeCode,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        AttendanceFilter filter = buildFilter(
                fromDate, toDate, device, null, null, employeeCode, null, null
        );
        return service.getDailySummary(filter, page, size);
    }

    @GetMapping("/filters")
    public FilterOptionsDto getFilterOptions() {
        return service.getFilterOptions();
    }

    @GetMapping("/logs/export")
    public ResponseEntity<byte[]> exportLogsCsv(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String device,
            @RequestParam(required = false) String verifyMode,
            @RequestParam(required = false) String direction,
            @RequestParam(required = false) String employeeCode,
            @RequestParam(defaultValue = "logDateTime") String sortBy,
            @RequestParam(defaultValue = "desc") String sortOrder
    ) {
        AttendanceFilter filter = buildFilter(
                fromDate, toDate, device, verifyMode, direction, employeeCode, sortBy, sortOrder
        );
        byte[] csvBytes = service.exportLogsAsCsv(filter).getBytes(StandardCharsets.UTF_8);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"attendance-logs.csv\"");
        return new ResponseEntity<byte[]>(csvBytes, headers, HttpStatus.OK);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_JSON)
                .body(Collections.singletonMap("error", ex.getMessage()));
    }

        @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
        public ResponseEntity<Map<String, String>> handleInvalidParameter(Exception ex) {
                return ResponseEntity.badRequest()
                                .contentType(MediaType.APPLICATION_JSON)
                                .body(Collections.singletonMap("error", "One or more request parameters are invalid"));
        }

        @ExceptionHandler({DataAccessException.class, CannotCreateTransactionException.class})
        public ResponseEntity<Map<String, String>> handleDatabaseUnavailable(Exception ex) {
                LOGGER.warn("Attendance database request failed", ex);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Collections.singletonMap("error", "Attendance data is temporarily unavailable"));
    }

    private static AttendanceFilter buildFilter(
            LocalDate fromDate,
            LocalDate toDate,
            String device,
            String verifyMode,
            String direction,
            String employeeCode,
            String sortBy,
            String sortOrder
    ) {
        AttendanceFilter filter = new AttendanceFilter();
        filter.setFromDate(fromDate);
        filter.setToDate(toDate);
        filter.setDevice(device);
        filter.setVerifyMode(verifyMode);
        filter.setDirection(direction);
        filter.setEmployeeCode(employeeCode);
        filter.setSortBy(sortBy);
        filter.setSortOrder(sortOrder);
        return filter;
    }
}
