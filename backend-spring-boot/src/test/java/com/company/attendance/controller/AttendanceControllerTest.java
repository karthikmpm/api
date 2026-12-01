package com.company.attendance.controller;

import com.company.attendance.dto.FilterOptionsDto;
import com.company.attendance.dto.PageResponse;
import com.company.attendance.service.AttendanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AttendanceControllerTest {

    private AttendanceService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(AttendanceService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new AttendanceController(service)).build();
    }

    @Test
    void filtersEndpointReturnsOptions() throws Exception {
        when(service.getFilterOptions()).thenReturn(new FilterOptionsDto(
                List.of("Test Device"), List.of("VS_FACE")));

        mockMvc.perform(get("/api/v1/attendance/filters"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.devices[0]").value("Test Device"))
                .andExpect(jsonPath("$.verifyModes[0]").value("VS_FACE"));
    }

    @Test
    void logsEndpointAcceptsDateAndPagingFilters() throws Exception {
        when(service.getLogs(any(), eq(0), eq(100)))
                .thenReturn(new PageResponse<>(List.of(), 0, 100, 0));

        mockMvc.perform(get("/api/v1/attendance/logs")
                        .param("fromDate", "2026-11-25")
                        .param("toDate", "2026-11-25")
                        .param("page", "0")
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.page").value(0));
    }

    @Test
    void dailySummaryEndpointReturnsPagedJson() throws Exception {
        when(service.getDailySummary(any(), eq(0), eq(50)))
                .thenReturn(new PageResponse<>(List.of(), 0, 50, 0));

        mockMvc.perform(get("/api/v1/attendance/daily-summary")
                        .param("fromDate", "2026-11-25")
                        .param("toDate", "2026-11-25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.size").value(50));
    }

    @Test
    void exportEndpointReturnsCsvAttachment() throws Exception {
        when(service.exportLogsAsCsv(any())).thenReturn("Employee Code\nMANUAL-001\n");

        mockMvc.perform(get("/api/v1/attendance/logs/export")
                        .param("employeeCode", "MANUAL-001"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"attendance-logs.csv\""))
                .andExpect(content().string("Employee Code\nMANUAL-001\n"));
    }

    @Test
    void databaseFailureDoesNotLeakInternalDetails() throws Exception {
        when(service.getFilterOptions()).thenThrow(new DataAccessResourceFailureException("internal SQL detail"));

        mockMvc.perform(get("/api/v1/attendance/filters"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error").value("Attendance data is temporarily unavailable"));
    }
}
