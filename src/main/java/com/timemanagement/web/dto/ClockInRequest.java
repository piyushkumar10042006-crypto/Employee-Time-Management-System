package com.timemanagement.web.dto;

import java.time.LocalDateTime;

/**
 * DTO for /api/attendance/clock-in payload.
 */
public class ClockInRequest {

    private String notes;
    private LocalDateTime clockInTime;

    public ClockInRequest() {
    }

    public ClockInRequest(String notes, LocalDateTime clockInTime) {
        this.notes = notes;
        this.clockInTime = clockInTime;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public LocalDateTime getClockInTime() {
        return clockInTime;
    }

    public void setClockInTime(LocalDateTime clockInTime) {
        this.clockInTime = clockInTime;
    }
}
