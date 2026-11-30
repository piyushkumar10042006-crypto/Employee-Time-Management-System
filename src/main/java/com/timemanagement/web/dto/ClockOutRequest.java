package com.timemanagement.web.dto;

import java.time.LocalDateTime;

/**
 * DTO for /api/attendance/clock-out payload.
 */
public class ClockOutRequest {

    private LocalDateTime clockOutTime;

    public ClockOutRequest() {
    }

    public ClockOutRequest(LocalDateTime clockOutTime) {
        this.clockOutTime = clockOutTime;
    }

    public LocalDateTime getClockOutTime() {
        return clockOutTime;
    }

    public void setClockOutTime(LocalDateTime clockOutTime) {
        this.clockOutTime = clockOutTime;
    }
}
