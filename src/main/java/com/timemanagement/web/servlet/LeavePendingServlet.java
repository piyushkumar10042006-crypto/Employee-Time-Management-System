package com.timemanagement.web.servlet;

import com.timemanagement.exception.DatabaseOperationException;
import com.timemanagement.model.LeaveRequest;
import com.timemanagement.model.User;
import com.timemanagement.service.LeaveService;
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
 * Returns pending leave requests for authorized Managers and Admins (/api/leaves/pending).
 * Enforces role-based authorization (HTTP 403 Forbidden for standard employees).
 */
@WebServlet(name = "LeavePendingServlet", urlPatterns = "/api/leaves/pending")
public class LeavePendingServlet extends HttpServlet {

    private static final Logger LOGGER = LoggerFactory.getLogger(LeavePendingServlet.class);
    private final LeaveService leaveService;

    public LeavePendingServlet() {
        this.leaveService = new LeaveService();
    }

    public LeavePendingServlet(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    @Override
    public void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = WebSecurityUtil.getAuthenticatedUser(req);
        if (user == null) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized: Please log in.");
            return;
        }

        if (!user.canApproveLeaves()) {
            LOGGER.warn("Unauthorized attempt by user {} (Role: {}) to access pending leaves.", user.getUserId(), user.getRole());
            JsonUtil.sendError(resp, HttpServletResponse.SC_FORBIDDEN,
                    "Forbidden: Only Managers and Admins are authorized to view pending leave requests.");
            return;
        }

        try {
            List<LeaveRequest> pendingLeaves = leaveService.getPendingLeaves();
            JsonUtil.sendSuccess(resp, HttpServletResponse.SC_OK, "Pending leave requests retrieved.", pendingLeaves);
        } catch (DatabaseOperationException ex) {
            LOGGER.error("Database error retrieving pending leaves: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error retrieving pending leaves.");
        } catch (Exception ex) {
            LOGGER.error("Unexpected error retrieving pending leaves: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "An unexpected error occurred.");
        }
    }
}
