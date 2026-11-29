package com.timemanagement.web.util;

import com.timemanagement.model.User;
import com.timemanagement.model.enums.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Security and Session Utility for Jakarta Servlets.
 * Manages per-client HttpSessions without mutating the desktop Swing SessionManager.
 */
public final class WebSecurityUtil {

    public static final String SESSION_USER_KEY = "LOGGED_IN_USER";

    private WebSecurityUtil() {
    }

    /**
     * Stores the authenticated user in the caller's HttpSession.
     * Prevents session fixation by invalidating any prior session if requested.
     */
    public static void createWebSession(HttpServletRequest request, User user) {
        HttpSession oldSession = request.getSession(false);
        if (oldSession != null) {
            oldSession.invalidate();
        }
        HttpSession newSession = request.getSession(true);
        newSession.setAttribute(SESSION_USER_KEY, user);
    }

    /**
     * Retrieves the authenticated user from the active HttpSession.
     */
    public static User getAuthenticatedUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object attr = session.getAttribute(SESSION_USER_KEY);
        if (attr instanceof User) {
            return (User) attr;
        }
        return null;
    }

    /**
     * Checks if the request is associated with an authenticated session.
     */
    public static boolean isAuthenticated(HttpServletRequest request) {
        return getAuthenticatedUser(request) != null;
    }

    /**
     * Checks if the user possesses any of the required roles.
     */
    public static boolean hasAnyRole(User user, Role... allowedRoles) {
        if (user == null || allowedRoles == null) {
            return false;
        }
        for (Role role : allowedRoles) {
            if (user.getRole() == role) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks if the user has leave approval permissions (Manager or Admin).
     */
    public static boolean canApproveLeaves(User user) {
        return user != null && user.canApproveLeaves();
    }

    /**
     * Terminates the active session.
     */
    public static void invalidateWebSession(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
