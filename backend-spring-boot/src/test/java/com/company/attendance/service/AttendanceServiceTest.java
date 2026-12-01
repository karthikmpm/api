package com.company.attendance.service;

import com.company.attendance.dto.AttendanceFilter;
import com.company.attendance.dto.AttendanceLogDto;
import com.company.attendance.repository.AttendanceDataRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AttendanceServiceTest {

    private AttendanceDataRepository repository;
    private AttendanceService service;

    @BeforeEach
    void setUp() {
        repository = mock(AttendanceDataRepository.class);
        service = new AttendanceService(repository);
    }

    @Test
    void rejectsNegativePageBeforeQueryingDatabase() {
        assertThrows(IllegalArgumentException.class,
                () -> service.getLogs(new AttendanceFilter(), -1, 100));

        verify(repository, never()).findLogs(any(), any(Integer.class), any(Long.class));
    }

    @Test
    void rejectsPageSizeAboveMaximumBeforeQueryingDatabase() {
        assertThrows(IllegalArgumentException.class,
                () -> service.getLogs(new AttendanceFilter(), 0, 501));

        verify(repository, never()).findLogs(any(), any(Integer.class), any(Long.class));
    }

    @Test
    void prefixesSpreadsheetFormulaAfterLeadingWhitespace() {
        AttendanceLogDto row = new AttendanceLogDto();
        row.setEmployeeCode("  =1+1");
        row.setUserName("  =1+1");
        row.setAttState("Unknown");
        when(repository.findLogs(any(), eq(10001), eq(0L))).thenReturn(List.of(row));

        String csv = service.exportLogsAsCsv(new AttendanceFilter());

        assertTrue(csv.contains("\"'  =1+1\""));
    }

    @Test
    void rejectsCsvExportOverConfiguredRowLimit() {
        AttendanceLogDto row = new AttendanceLogDto();
        when(repository.findLogs(any(), eq(10001), eq(0L)))
                .thenReturn(Collections.nCopies(10001, row));

        assertThrows(IllegalArgumentException.class,
                () -> service.exportLogsAsCsv(new AttendanceFilter()));
    }
}