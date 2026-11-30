package com.timemanagement.web.servlet;

import com.fasterxml.jackson.core.JsonParseException;
import com.timemanagement.exception.AttendanceException;
import com.timemanagement.exception.DatabaseOperationException;
import com.timemanagement.model.AttendanceRecord;
import com.timemanagement.model.User;
import com.timemanagement.service.AttendanceService;
import com.timemanagement.web.dto.ClockOutRequest;
import com.timemanagement.web.util.JsonUtil;
import com.timemanagement.web.util.WebSecurityUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Optional;

/**
 * Handles employee clock-out (/api/attendance/clock-out).
 * Computes duration, overnight shift handling, and closes active session.
 */
@WebServlet(name = "AttendanceClockOutServlet", urlPatterns = "/api/attendance/clock-out")
public class AttendanceClockOutServlet extends HttpServlet {

    private static final Logger LOGGER = LoggerFactory.getLogger(AttendanceClockOutServlet.class);
    private final AttendanceService attendanceService;

    public AttendanceClockOutServlet() {
        this.attendanceService = new AttendanceService();
    }

    public AttendanceClockOutServlet(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @Override
    public void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = WebSecurityUtil.getAuthenticatedUser(req);
        if (user == null) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized: Please log in.");
            return;
        }

        ClockOutRequest body = null;
        try {
            body = JsonUtil.readJson(req, ClockOutRequest.class);
        } catch (JsonParseException ex) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Malformed JSON request body.");
            return;
        }

        try {
                        // Capture the active record before closing the shift.
                        Optional<AttendanceRecord> activeRecord =
                        attendanceService.getActiveShift(user.getUserId());

                // Always use server time; do not trust client-supplied timestamps.
                boolean success = attendanceService.clockOut(user);

                if (!success) {
                    JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST,
                            "Failed to record clock-out.");
                    return;
                }

                // Fetch the exact completed record, including overnight shifts.
                Optional<AttendanceRecord> updatedRecord = Optional.empty();

                if (activeRecord.isPresent()) {
                    updatedRecord = attendanceService.getAttendanceRecord(
                            activeRecord.get().getRecordId(), user.getUserId());
                }

                JsonUtil.sendSuccess(resp, HttpServletResponse.SC_OK,
                        "Clock-out recorded successfully.", updatedRecord.orElse(null));
        } catch (AttendanceException ex) {
            LOGGER.warn("Clock-out rejected for user {}: {}", user.getUserId(), ex.getMessage());
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, ex.getMessage());
        } catch (DatabaseOperationException ex) {
            LOGGER.error("Database error during clock-out: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to record clock-out due to a database error.");
        } catch (Exception ex) {
            LOGGER.error("Unexpected error during clock-out: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "An unexpected error occurred.");
        }
    }
}
