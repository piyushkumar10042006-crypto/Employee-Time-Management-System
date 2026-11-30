package com.timemanagement.web.dto;

import com.timemanagement.model.enums.LeaveStatus;

/**
 * DTO for /api/leaves/review JSON payload.
 */
public class LeaveReviewRequest {

    private int leaveId;
    private LeaveStatus status;

    public LeaveReviewRequest() {
    }

    public LeaveReviewRequest(int leaveId, LeaveStatus status) {
        this.leaveId = leaveId;
        this.status = status;
    }

    public int getLeaveId() {
        return leaveId;
    }

    public void setLeaveId(int leaveId) {
        this.leaveId = leaveId;
    }

    public LeaveStatus getStatus() {
        return status;
    }

    public void setStatus(LeaveStatus status) {
        this.status = status;
    }
}
