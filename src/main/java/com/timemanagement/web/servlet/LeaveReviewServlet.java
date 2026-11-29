package com.timemanagement.web.servlet;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.timemanagement.exception.DatabaseOperationException;
import com.timemanagement.exception.TimeManagementException;
import com.timemanagement.model.User;
import com.timemanagement.model.enums.LeaveStatus;
import com.timemanagement.service.LeaveService;
import com.timemanagement.web.dto.LeaveReviewRequest;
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
 * Handles leave review (approval/rejection) by authorized Managers and Admins (/api/leaves/review).
 * Enforces role-based authorization (HTTP 403 Forbidden for non-reviewers) and atomic transaction handling.
 */
@WebServlet(name = "LeaveReviewServlet", urlPatterns = "/api/leaves/review")
public class LeaveReviewServlet extends HttpServlet {

    private static final Logger LOGGER = LoggerFactory.getLogger(LeaveReviewServlet.class);
    private final LeaveService leaveService;

    public LeaveReviewServlet() {
        this.leaveService = new LeaveService();
    }

    public LeaveReviewServlet(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    @Override
    public void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = WebSecurityUtil.getAuthenticatedUser(req);
        if (user == null) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized: Please log in.");
            return;
        }

        if (!user.canApproveLeaves()) {
            LOGGER.warn("Unauthorized review attempt by user {} (Role: {}).", user.getUserId(), user.getRole());
            JsonUtil.sendError(resp, HttpServletResponse.SC_FORBIDDEN,
                    "Forbidden: Only Managers and Admins are authorized to review leave requests.");
            return;
        }

        LeaveReviewRequest body;
        try {
            body = JsonUtil.readJson(req, LeaveReviewRequest.class);
        } catch (JsonParseException | JsonMappingException ex) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Malformed JSON request body: " + ex.getOriginalMessage());
            return;
        }

        if (body == null || body.getLeaveId() <= 0 || body.getStatus() == null) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Valid leaveId and review status (APPROVED or REJECTED) are required.");
            return;
        }

        if (body.getStatus() != LeaveStatus.APPROVED && body.getStatus() != LeaveStatus.REJECTED) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Invalid review status. Status must be APPROVED or REJECTED.");
            return;
        }

        try {
            boolean updated = leaveService.reviewLeave(body.getLeaveId(), body.getStatus(), user);
            if (!updated) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_NOT_FOUND, "Leave request not found or could not be updated.");
                return;
            }

            JsonUtil.sendSuccess(resp, HttpServletResponse.SC_OK,
                    String.format("Leave request #%d has been successfully %s.", body.getLeaveId(), body.getStatus().name()),
                    null);
        } catch (DatabaseOperationException ex) {
            LOGGER.error("Database error during leave review: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error during leave review.");
        } catch (TimeManagementException ex) {
            LOGGER.warn("Leave review rejected: {}", ex.getMessage());
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, ex.getMessage());
        } catch (Exception ex) {
            LOGGER.error("Unexpected error reviewing leave: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "An unexpected error occurred.");
        }
    }
}
