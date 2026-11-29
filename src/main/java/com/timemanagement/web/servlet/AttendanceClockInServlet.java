package com.timemanagement.web.servlet;

import com.fasterxml.jackson.core.JsonParseException;
import com.timemanagement.exception.AttendanceException;
import com.timemanagement.exception.DatabaseOperationException;
import com.timemanagement.model.AttendanceRecord;
import com.timemanagement.model.User;
import com.timemanagement.service.AttendanceService;
import com.timemanagement.web.dto.ClockInRequest;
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

/**
 * Handles employee clock-in (/api/attendance/clock-in).
 * Uses authenticated user from session. Prevents duplicate clock-ins.
 */
@WebServlet(name = "AttendanceClockInServlet", urlPatterns = "/api/attendance/clock-in")
public class AttendanceClockInServlet extends HttpServlet {

    private static final Logger LOGGER = LoggerFactory.getLogger(AttendanceClockInServlet.class);
    private final AttendanceService attendanceService;

    public AttendanceClockInServlet() {
        this.attendanceService = new AttendanceService();
    }

    public AttendanceClockInServlet(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @Override
    public void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = WebSecurityUtil.getAuthenticatedUser(req);
        if (user == null) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized: Please log in.");
            return;
        }

        ClockInRequest body = null;
        try {
            body = JsonUtil.readJson(req, ClockInRequest.class);
        } catch (JsonParseException ex) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Malformed JSON request body.");
            return;
        }

        String notes = body != null ? body.getNotes() : null;

        try {
            AttendanceRecord record;
            if (body != null && body.getClockInTime() != null) {
                record = attendanceService.clockIn(user, body.getClockInTime(), notes);
            } else {
                record = attendanceService.clockIn(user, notes);
            }

            JsonUtil.sendSuccess(resp, HttpServletResponse.SC_CREATED, "Clock-in recorded successfully.", record);
        } catch (AttendanceException ex) {
            LOGGER.warn("Clock-in rejected for user {}: {}", user.getUserId(), ex.getMessage());
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, ex.getMessage());
        } catch (DatabaseOperationException ex) {
            LOGGER.error("Database error during clock-in: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to record clock-in due to a database error.");
        } catch (Exception ex) {
            LOGGER.error("Unexpected error during clock-in: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "An unexpected error occurred.");
        }
    }
}
