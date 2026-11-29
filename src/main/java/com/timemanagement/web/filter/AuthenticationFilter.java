package com.timemanagement.web.filter;

import com.timemanagement.web.util.JsonUtil;
import com.timemanagement.web.util.WebSecurityUtil;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Intercepts requests to protected API endpoints (/api/attendance/*, /api/leaves/*)
 * and enforces session authentication. Unauthenticated requests receive HTTP 401 Unauthorized.
 */
@WebFilter(urlPatterns = {"/api/attendance/*", "/api/leaves/*"})
public class AuthenticationFilter implements Filter {

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        // No-op
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        // Security headers
        httpResponse.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        httpResponse.setHeader("Pragma", "no-cache");
        httpResponse.setDateHeader("Expires", 0);

        if (!WebSecurityUtil.isAuthenticated(httpRequest)) {
            JsonUtil.sendError(httpResponse, HttpServletResponse.SC_UNAUTHORIZED,
                    "Unauthorized: Active authentication session required. Please log in via /api/login.");
            return;
        }

        chain.doFilter(request, response);
    }

    @Override
    public void destroy() {
        // No-op
    }
}
