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
import java.util.Optional;

/**
 * Returns today's attendance record (or active shift) for the authenticated employee (/api/attendance/today).
 */
@WebServlet(name = "AttendanceTodayServlet", urlPatterns = "/api/attendance/today")
public class AttendanceTodayServlet extends HttpServlet {

    private static final Logger LOGGER = LoggerFactory.getLogger(AttendanceTodayServlet.class);
    private final AttendanceService attendanceService;

    public AttendanceTodayServlet() {
        this.attendanceService = new AttendanceService();
    }

    public AttendanceTodayServlet(AttendanceService attendanceService) {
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
            Optional<AttendanceRecord> todayRecord = attendanceService.getTodayRecord(user.getUserId());
            JsonUtil.sendSuccess(resp, HttpServletResponse.SC_OK, "Today's attendance retrieved.", todayRecord.orElse(null));
        } catch (DatabaseOperationException ex) {
            LOGGER.error("Database error retrieving today's attendance: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error retrieving today's record.");
        } catch (Exception ex) {
            LOGGER.error("Unexpected error retrieving today's attendance: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "An unexpected error occurred.");
        }
    }
}
