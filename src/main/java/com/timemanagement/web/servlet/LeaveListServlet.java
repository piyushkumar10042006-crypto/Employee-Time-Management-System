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
 * Returns personal leave requests for the authenticated user (/api/leaves).
 */
@WebServlet(name = "LeaveListServlet", urlPatterns = "/api/leaves")
public class LeaveListServlet extends HttpServlet {

    private static final Logger LOGGER = LoggerFactory.getLogger(LeaveListServlet.class);
    private final LeaveService leaveService;

    public LeaveListServlet() {
        this.leaveService = new LeaveService();
    }

    public LeaveListServlet(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    @Override
    public void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = WebSecurityUtil.getAuthenticatedUser(req);
        if (user == null) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized: Please log in.");
            return;
        }

        try {
            List<LeaveRequest> list = leaveService.getUserLeaves(user.getUserId());
            JsonUtil.sendSuccess(resp, HttpServletResponse.SC_OK, "Personal leave requests retrieved.", list);
        } catch (DatabaseOperationException ex) {
            LOGGER.error("Database error retrieving personal leaves: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error retrieving leave requests.");
        } catch (Exception ex) {
            LOGGER.error("Unexpected error retrieving personal leaves: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "An unexpected error occurred.");
        }
    }
}
