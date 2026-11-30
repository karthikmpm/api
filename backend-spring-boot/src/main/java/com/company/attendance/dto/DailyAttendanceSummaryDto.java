package com.company.attendance.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Aggregated daily attendance row (First In, Last Out, Working Hours) per employee per date.
 */
public class DailyAttendanceSummaryDto {

    private LocalDate attendanceDate;
    private String employeeCode;
    private String userName;
    private String deviceName;
    private LocalDateTime firstIn;
    private LocalDateTime lastOut;
    private LocalDateTime firstCheckIn;
    private LocalDateTime lastCheckOut;
    private int totalPunches;
    private long workingMinutes;
    private String workingHoursFormatted;
    private String status;

    public LocalDate getAttendanceDate() {
        return attendanceDate;
    }

    public void setAttendanceDate(LocalDate attendanceDate) {
        this.attendanceDate = attendanceDate;
    }

    public String getEmployeeCode() {
        return employeeCode;
    }

    public void setEmployeeCode(String employeeCode) {
        this.employeeCode = employeeCode;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getDeviceName() {
        return deviceName;
    }

    public void setDeviceName(String deviceName) {
        this.deviceName = deviceName;
    }

    public LocalDateTime getFirstIn() {
        return firstIn;
    }

    public void setFirstIn(LocalDateTime firstIn) {
        this.firstIn = firstIn;
    }

    public LocalDateTime getLastOut() {
        return lastOut;
    }

    public void setLastOut(LocalDateTime lastOut) {
        this.lastOut = lastOut;
    }

    public LocalDateTime getFirstCheckIn() {
        return firstCheckIn;
    }

    public void setFirstCheckIn(LocalDateTime firstCheckIn) {
        this.firstCheckIn = firstCheckIn;
    }

    public LocalDateTime getLastCheckOut() {
        return lastCheckOut;
    }

    public void setLastCheckOut(LocalDateTime lastCheckOut) {
        this.lastCheckOut = lastCheckOut;
    }

    public int getTotalPunches() {
        return totalPunches;
    }

    public void setTotalPunches(int totalPunches) {
        this.totalPunches = totalPunches;
    }

    public long getWorkingMinutes() {
        return workingMinutes;
    }

    public void setWorkingMinutes(long workingMinutes) {
        this.workingMinutes = workingMinutes;
    }

    public String getWorkingHoursFormatted() {
        return workingHoursFormatted;
    }

    public void setWorkingHoursFormatted(String workingHoursFormatted) {
        this.workingHoursFormatted = workingHoursFormatted;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
