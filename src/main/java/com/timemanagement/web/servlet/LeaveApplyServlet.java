package com.timemanagement.web.servlet;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.timemanagement.exception.InsufficientLeaveException;
import com.timemanagement.exception.TimeManagementException;
import com.timemanagement.model.LeaveRequest;
import com.timemanagement.model.User;
import com.timemanagement.service.LeaveService;
import com.timemanagement.web.dto.LeaveApplyRequest;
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
 * Handles employee leave application (/api/leaves/apply).
 * Validates date ranges and leave balances.
 */
@WebServlet(name = "LeaveApplyServlet", urlPatterns = "/api/leaves/apply")
public class LeaveApplyServlet extends HttpServlet {

    private static final Logger LOGGER = LoggerFactory.getLogger(LeaveApplyServlet.class);
    private final LeaveService leaveService;

    public LeaveApplyServlet() {
        this.leaveService = new LeaveService();
    }

    public LeaveApplyServlet(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    @Override
    public void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = WebSecurityUtil.getAuthenticatedUser(req);
        if (user == null) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized: Please log in.");
            return;
        }

        LeaveApplyRequest body;
        try {
            body = JsonUtil.readJson(req, LeaveApplyRequest.class);
        } catch (JsonParseException | JsonMappingException ex) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Malformed JSON request body: " + ex.getOriginalMessage());
            return;
        }

        if (body == null || body.getLeaveType() == null || body.getStartDate() == null || body.getEndDate() == null) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Leave type, start date, and end date are required.");
            return;
        }

        try {
            LeaveRequest created = leaveService.applyLeave(user, body.getLeaveType(), body.getStartDate(), body.getEndDate(), body.getReason());
            JsonUtil.sendSuccess(resp, HttpServletResponse.SC_CREATED, "Leave application submitted successfully.", created);
        } catch (InsufficientLeaveException ex) {
            LOGGER.warn("Leave application rejected for user {}: {}", user.getUserId(), ex.getMessage());
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, ex.getMessage());
        } catch (TimeManagementException ex) {
            LOGGER.warn("Invalid leave parameters for user {}: {}", user.getUserId(), ex.getMessage());
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, ex.getMessage());
        } catch (Exception ex) {
            LOGGER.error("Unexpected error applying for leave: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "An unexpected server error occurred.");
        }
    }
}
