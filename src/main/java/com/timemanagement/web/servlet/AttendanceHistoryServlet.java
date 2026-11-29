package com.timemanagement.web.servlet;

import com.timemanagement.exception.DatabaseOperationException;
import com.timemanagement.model.AttendanceRecord;
import com.timemanagement.model.User;
import com.timemanagement.service.AttendanceService;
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
import java.util.List;

/**
 * Returns attendance history for the authenticated employee (/api/attendance/history).
 */
@WebServlet(name = "AttendanceHistoryServlet", urlPatterns = "/api/attendance/history")
public class AttendanceHistoryServlet extends HttpServlet {

    private static final Logger LOGGER = LoggerFactory.getLogger(AttendanceHistoryServlet.class);
    private final AttendanceService attendanceService;

    public AttendanceHistoryServlet() {
        this.attendanceService = new AttendanceService();
    }

    public AttendanceHistoryServlet(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @Override
    public void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = WebSecurityUtil.getAuthenticatedUser(req);
        if (user == null) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized: Please log in.");
            return;
        }

        try {
            List<AttendanceRecord> history = attendanceService.getUserAttendanceHistory(user.getUserId());
            JsonUtil.sendSuccess(resp, HttpServletResponse.SC_OK, "Attendance history retrieved.", history);
        } catch (DatabaseOperationException ex) {
            LOGGER.error("Database error retrieving attendance history: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error retrieving attendance history.");
        } catch (Exception ex) {
            LOGGER.error("Unexpected error retrieving attendance history: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "An unexpected error occurred.");
        }
    }
}
