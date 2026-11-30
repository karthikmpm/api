package com.company.attendance.dto;

import java.util.List;

/**
 * Available dropdown values for the attendance filter bar.
 */
public class FilterOptionsDto {

    private List<String> devices;
    private List<String> verifyModes;

    public FilterOptionsDto() {
    }

    public FilterOptionsDto(List<String> devices, List<String> verifyModes) {
        this.devices = devices;
        this.verifyModes = verifyModes;
    }

    public List<String> getDevices() {
        return devices;
    }

    public void setDevices(List<String> devices) {
        this.devices = devices;
    }

    public List<String> getVerifyModes() {
        return verifyModes;
    }

    public void setVerifyModes(List<String> verifyModes) {
        this.verifyModes = verifyModes;
    }
}
