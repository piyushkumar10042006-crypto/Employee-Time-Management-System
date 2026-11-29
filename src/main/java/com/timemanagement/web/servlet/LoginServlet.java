package com.timemanagement.web.servlet;

import com.fasterxml.jackson.core.JsonParseException;
import com.timemanagement.exception.AuthenticationException;
import com.timemanagement.exception.DatabaseOperationException;
import com.timemanagement.model.User;
import com.timemanagement.service.AuthService;
import com.timemanagement.web.dto.LoginRequest;
import com.timemanagement.web.dto.SafeUserDTO;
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
 * Handles user authentication for the Web API.
 * Uses AuthService.authenticate() and binds authenticated identity to HttpSession.
 * Strict Security Invariant: Never invokes desktop SessionManager and never leaks password hashes.
 */
@WebServlet(name = "LoginServlet", urlPatterns = "/api/login")
public class LoginServlet extends HttpServlet {

    private static final Logger LOGGER = LoggerFactory.getLogger(LoginServlet.class);
    private final AuthService authService;

    public LoginServlet() {
        this.authService = new AuthService();
    }

    public LoginServlet(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        LoginRequest loginReq;
        try {
            loginReq = JsonUtil.readJson(req, LoginRequest.class);
        } catch (JsonParseException ex) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Malformed JSON request body.");
            return;
        }

        if (loginReq == null || loginReq.getEmail() == null || loginReq.getEmail().trim().isEmpty()
                || loginReq.getPassword() == null || loginReq.getPassword().trim().isEmpty()) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Email and password must not be empty.");
            return;
        }

        try {
            User user = authService.authenticate(loginReq.getEmail().trim(), loginReq.getPassword().trim());
            WebSecurityUtil.createWebSession(req, user);

            SafeUserDTO safeUser = SafeUserDTO.fromUser(user);
            JsonUtil.sendSuccess(resp, HttpServletResponse.SC_OK, "Authentication successful.", safeUser);
        } catch (AuthenticationException ex) {
            LOGGER.warn("Authentication failed for email {}: {}", loginReq.getEmail(), ex.getMessage());
            JsonUtil.sendError(resp, HttpServletResponse.SC_UNAUTHORIZED, ex.getMessage());
        } catch (DatabaseOperationException ex) {
            LOGGER.error("Database error during login: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "A database error occurred. Please try again later.");
        } catch (Exception ex) {
            LOGGER.error("Unexpected error during login: {}", ex.getMessage(), ex);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "An unexpected server error occurred.");
        }
    }
}
