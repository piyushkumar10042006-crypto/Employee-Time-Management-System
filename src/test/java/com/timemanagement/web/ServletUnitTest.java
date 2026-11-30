package com.timemanagement.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.timemanagement.exception.AttendanceException;
import com.timemanagement.exception.AuthenticationException;
import com.timemanagement.exception.InsufficientLeaveException;
import com.timemanagement.exception.TimeManagementException;
import com.timemanagement.model.AttendanceRecord;
import com.timemanagement.model.Employee;
import com.timemanagement.model.LeaveRequest;
import com.timemanagement.model.Manager;
import com.timemanagement.model.User;
import com.timemanagement.model.enums.AttendanceStatus;
import com.timemanagement.model.enums.LeaveStatus;
import com.timemanagement.model.enums.LeaveType;
import com.timemanagement.model.enums.Role;
import com.timemanagement.service.AttendanceService;
import com.timemanagement.service.AuthService;
import com.timemanagement.service.LeaveService;
import com.timemanagement.web.filter.AuthenticationFilter;
import com.timemanagement.web.servlet.AttendanceClockInServlet;
import com.timemanagement.web.servlet.AttendanceClockOutServlet;
import com.timemanagement.web.servlet.AttendanceHistoryServlet;
import com.timemanagement.web.servlet.AttendanceTodayServlet;
import com.timemanagement.web.servlet.LeaveApplyServlet;
import com.timemanagement.web.servlet.LeaveListServlet;
import com.timemanagement.web.servlet.LeavePendingServlet;
import com.timemanagement.web.servlet.LeaveReviewServlet;
import com.timemanagement.web.servlet.LoginServlet;
import com.timemanagement.web.servlet.LogoutServlet;
import com.timemanagement.web.util.JsonUtil;
import com.timemanagement.web.util.WebSecurityUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.BufferedReader;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Comprehensive Unit Tests for Jakarta Servlets, Security Filters, and Role-Based Authorization.
 */
public class ServletUnitTest {

    private HttpServletRequest request;
    private HttpServletResponse response;
    private HttpSession session;
    private StringWriter responseWriter;

    private AuthService authService;
    private AttendanceService attendanceService;
    private LeaveService leaveService;

    private User sampleEmployee;
    private User sampleManager;

    @BeforeEach
    void setUp() throws Exception {
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        session = mock(HttpSession.class);
        responseWriter = new StringWriter();

        when(response.getWriter()).thenReturn(new PrintWriter(responseWriter));

        authService = mock(AuthService.class);
        attendanceService = mock(AttendanceService.class);
        leaveService = mock(LeaveService.class);

        sampleEmployee = new Employee(10, "John Doe", "john@example.com", "$2a$12$hashsecret", "Engineering", 20, 30.0);
        sampleManager = new Manager(20, "Alice Smith", "alice@example.com", "$2a$12$hashsecret", "Engineering", 25);
    }

    private void setRequestBody(String json) throws Exception {
        BufferedReader reader = new BufferedReader(new StringReader(json));
        when(request.getReader()).thenReturn(reader);
    }

    private JsonNode getResponseJson() throws Exception {
        return JsonUtil.getMapper().readTree(responseWriter.toString());
    }

    // ==========================================
    // 1. Authentication & Session Tests
    // ==========================================

    @Test
    @DisplayName("LoginServlet - Successful Login returns 200 and SafeUserDTO (no password)")
    void testLoginSuccess() throws Exception {
        when(authService.authenticate("john@example.com", "secret123")).thenReturn(sampleEmployee);
        when(request.getSession(true)).thenReturn(session);

        setRequestBody("{\"email\":\"john@example.com\",\"password\":\"secret123\"}");

        LoginServlet servlet = new LoginServlet(authService);
        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_OK);
        verify(session).setAttribute(eq(WebSecurityUtil.SESSION_USER_KEY), eq(sampleEmployee));

        JsonNode json = getResponseJson();
        assertTrue(json.get("success").asBoolean());
        assertEquals("John Doe", json.get("data").get("name").asText());
        assertEquals("john@example.com", json.get("data").get("email").asText());
        assertEquals("EMPLOYEE", json.get("data").get("role").asText());
        // Verify password is NOT exposed
        assertNull(json.get("data").get("password"));
        assertFalse(responseWriter.toString().contains("$2a$12$hashsecret"));
    }

    @Test
    @DisplayName("LoginServlet - Preserves leading and trailing password spaces")
    void testLoginPreservesPasswordSpaces() throws Exception {
        String passwordWithSpaces = " secret123 ";

        when(authService.authenticate("john@example.com", passwordWithSpaces))
                .thenReturn(sampleEmployee);
        when(request.getSession(true)).thenReturn(session);

        setRequestBody(
                JsonUtil.getMapper().writeValueAsString(
                        java.util.Map.of(
                                "email", " john@example.com ",
                                "password", passwordWithSpaces
                        )
                )
        );

        LoginServlet servlet = new LoginServlet(authService);
        servlet.doPost(request, response);

        verify(authService).authenticate("john@example.com", passwordWithSpaces);
        verify(response).setStatus(HttpServletResponse.SC_OK);
    }

    @Test
    @DisplayName("LoginServlet - Invalid credentials returns 401 Unauthorized")
    void testLoginInvalidCredentials() throws Exception {
        when(authService.authenticate("john@example.com", "wrongpass"))
                .thenThrow(new AuthenticationException("Invalid email or password. Please try again."));

        setRequestBody("{\"email\":\"john@example.com\",\"password\":\"wrongpass\"}");

        LoginServlet servlet = new LoginServlet(authService);
        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        JsonNode json = getResponseJson();
        assertFalse(json.get("success").asBoolean());
        assertTrue(json.get("error").asText().contains("Invalid email or password"));
    }

    @Test
    @DisplayName("LoginServlet - Empty payload returns 400 Bad Request")
    void testLoginEmptyPayload() throws Exception {
        setRequestBody("{\"email\":\"\",\"password\":\"\"}");

        LoginServlet servlet = new LoginServlet(authService);
        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        JsonNode json = getResponseJson();
        assertFalse(json.get("success").asBoolean());
    }

    @Test
    @DisplayName("LogoutServlet - Invalidates session and returns 200")
    void testLogoutSuccess() throws Exception {
        when(request.getSession(false)).thenReturn(session);

        LogoutServlet servlet = new LogoutServlet();
        servlet.doPost(request, response);

        verify(session).invalidate();
        verify(response).setStatus(HttpServletResponse.SC_OK);
        JsonNode json = getResponseJson();
        assertTrue(json.get("success").asBoolean());
    }

    // ==========================================
    // 2. Authentication Filter Tests
    // ==========================================

    @Test
    @DisplayName("AuthenticationFilter - Blocks unauthenticated requests with 401")
    void testAuthFilterBlocksUnauthenticated() throws Exception {
        when(request.getSession(false)).thenReturn(null);
        FilterChain chain = mock(FilterChain.class);

        AuthenticationFilter filter = new AuthenticationFilter();
        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(chain, never()).doFilter(any(), any());
        JsonNode json = getResponseJson();
        assertFalse(json.get("success").asBoolean());
    }

    @Test
    @DisplayName("AuthenticationFilter - Passes authenticated requests through")
    void testAuthFilterPassesAuthenticated() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(WebSecurityUtil.SESSION_USER_KEY)).thenReturn(sampleEmployee);
        FilterChain chain = mock(FilterChain.class);

        AuthenticationFilter filter = new AuthenticationFilter();
        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    // ==========================================
    // 3. Attendance Servlets Tests
    // ==========================================

    @Test
    @DisplayName("AttendanceClockInServlet - Successful Clock-In returns 201 Created")
    void testClockInSuccess() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(WebSecurityUtil.SESSION_USER_KEY)).thenReturn(sampleEmployee);

        AttendanceRecord mockRecord = new AttendanceRecord(101, 10, LocalDate.now(), LocalTime.of(9, 0),
                null, null, 0.0, 0.0, AttendanceStatus.PRESENT, "Morning shift");
        when(attendanceService.clockIn(eq(sampleEmployee), anyString())).thenReturn(mockRecord);

        setRequestBody("{\"notes\":\"Morning shift\"}");

        AttendanceClockInServlet servlet = new AttendanceClockInServlet(attendanceService);
        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_CREATED);
        JsonNode json = getResponseJson();
        assertTrue(json.get("success").asBoolean());
        assertEquals(101, json.get("data").get("recordId").asInt());
    }

    @Test
    @DisplayName("AttendanceClockInServlet - Duplicate Clock-In returns 400 Bad Request")
    void testDuplicateClockInPrevention() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(WebSecurityUtil.SESSION_USER_KEY)).thenReturn(sampleEmployee);

        when(attendanceService.clockIn(eq(sampleEmployee), any()))
                .thenThrow(new AttendanceException("You already have an active clock-in session. Please clock out before starting a new shift."));

        setRequestBody("{}");

        AttendanceClockInServlet servlet = new AttendanceClockInServlet(attendanceService);
        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        JsonNode json = getResponseJson();
        assertFalse(json.get("success").asBoolean());
        assertTrue(json.get("error").asText().contains("active clock-in session"));
    }

    @Test
    @DisplayName("AttendanceClockOutServlet - Successful Clock-Out returns 200")
    void testClockOutSuccess() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(WebSecurityUtil.SESSION_USER_KEY)).thenReturn(sampleEmployee);

        AttendanceRecord active = new AttendanceRecord(
            101, 10, LocalDate.now(),
            LocalTime.of(9, 0), null, null, 0.0, 0.0,
            AttendanceStatus.PRESENT, null);

        AttendanceRecord updated = new AttendanceRecord(
            101, 10, LocalDate.now(),
            LocalTime.of(9, 0), LocalDate.now(), LocalTime.of(17, 0),
            8.0, 0.0, AttendanceStatus.PRESENT, null);

        when(attendanceService.getActiveShift(10))
            .thenReturn(Optional.of(active));
        when(attendanceService.clockOut(eq(sampleEmployee))).thenReturn(true);
        when(attendanceService.getAttendanceRecord(101, 10))
            .thenReturn(Optional.of(updated));
        setRequestBody("{}");

        AttendanceClockOutServlet servlet = new AttendanceClockOutServlet(attendanceService);
        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_OK);
        JsonNode json = getResponseJson();
        assertTrue(json.get("success").asBoolean());
        assertEquals(8.0, json.get("data").get("hoursWorked").asDouble());
    }

    @Test
    @DisplayName("AttendanceTodayServlet - Returns today's record")
    void testTodayRecord() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(WebSecurityUtil.SESSION_USER_KEY)).thenReturn(sampleEmployee);

        AttendanceRecord record = new AttendanceRecord(101, 10, LocalDate.now(), LocalTime.of(9, 0),
                null, null, 0.0, 0.0, AttendanceStatus.PRESENT, "Test");
        when(attendanceService.getTodayRecord(10)).thenReturn(Optional.of(record));

        AttendanceTodayServlet servlet = new AttendanceTodayServlet(attendanceService);
        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_OK);
        JsonNode json = getResponseJson();
        assertTrue(json.get("success").asBoolean());
        assertEquals(101, json.get("data").get("recordId").asInt());
    }

    @Test
    @DisplayName("AttendanceHistoryServlet - Returns user attendance list")
    void testAttendanceHistory() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(WebSecurityUtil.SESSION_USER_KEY)).thenReturn(sampleEmployee);

        when(attendanceService.getUserAttendanceHistory(10)).thenReturn(Collections.emptyList());

        AttendanceHistoryServlet servlet = new AttendanceHistoryServlet(attendanceService);
        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_OK);
        JsonNode json = getResponseJson();
        assertTrue(json.get("success").asBoolean());
        assertTrue(json.get("data").isArray());
    }

    // ==========================================
    // 4. Leave Management Servlets Tests
    // ==========================================

    @Test
    @DisplayName("LeaveApplyServlet - Valid request returns 201 Created")
    void testLeaveApplySuccess() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(WebSecurityUtil.SESSION_USER_KEY)).thenReturn(sampleEmployee);

        LocalDate start = LocalDate.now().plusDays(2);
        LocalDate end = LocalDate.now().plusDays(4);

        LeaveRequest req = new LeaveRequest(50, 10, LeaveType.VACATION, start, end, 3, "Vacation trip", LeaveStatus.PENDING, null, null);
        when(leaveService.applyLeave(eq(sampleEmployee), eq(LeaveType.VACATION), eq(start), eq(end), eq("Vacation trip")))
                .thenReturn(req);

        setRequestBody(String.format("{\"leaveType\":\"VACATION\",\"startDate\":\"%s\",\"endDate\":\"%s\",\"reason\":\"Vacation trip\"}", start, end));

        LeaveApplyServlet servlet = new LeaveApplyServlet(leaveService);
        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_CREATED);
        JsonNode json = getResponseJson();
        assertTrue(json.get("success").asBoolean());
        assertEquals(50, json.get("data").get("leaveId").asInt());
    }

    @Test
    @DisplayName("LeaveApplyServlet - Insufficient balance returns 400 Bad Request")
    void testLeaveApplyInsufficientBalance() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(WebSecurityUtil.SESSION_USER_KEY)).thenReturn(sampleEmployee);

        LocalDate start = LocalDate.now().plusDays(1);
        LocalDate end = LocalDate.now().plusDays(30);

        when(leaveService.applyLeave(eq(sampleEmployee), any(), any(), any(), any()))
                .thenThrow(new InsufficientLeaveException("Insufficient leave balance! You have 20 day(s) available, but requested 30 day(s)."));

        setRequestBody(String.format("{\"leaveType\":\"CASUAL\",\"startDate\":\"%s\",\"endDate\":\"%s\",\"reason\":\"Long trip\"}", start, end));

        LeaveApplyServlet servlet = new LeaveApplyServlet(leaveService);
        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        JsonNode json = getResponseJson();
        assertFalse(json.get("success").asBoolean());
        assertTrue(json.get("error").asText().contains("Insufficient leave balance"));
    }

    @Test
    @DisplayName("LeaveListServlet - Returns personal leave list")
    void testLeaveList() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(WebSecurityUtil.SESSION_USER_KEY)).thenReturn(sampleEmployee);

        when(leaveService.getUserLeaves(10)).thenReturn(Collections.emptyList());

        LeaveListServlet servlet = new LeaveListServlet(leaveService);
        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_OK);
        JsonNode json = getResponseJson();
        assertTrue(json.get("success").asBoolean());
        assertTrue(json.get("data").isArray());
    }

    @Test
    @DisplayName("LeavePendingServlet - Manager allowed (200), Employee forbidden (403)")
    void testLeavePendingAuthorization() throws Exception {
        LeavePendingServlet servlet = new LeavePendingServlet(leaveService);

        // Case A: Employee attempts to view pending leaves -> 403 Forbidden
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(WebSecurityUtil.SESSION_USER_KEY)).thenReturn(sampleEmployee);

        servlet.doGet(request, response);
        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        JsonNode jsonEmp = getResponseJson();
        assertFalse(jsonEmp.get("success").asBoolean());
        assertTrue(jsonEmp.get("error").asText().contains("Only Managers and Admins"));

        // Case B: Manager views pending leaves -> 200 OK
        responseWriter = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(responseWriter));
        when(session.getAttribute(WebSecurityUtil.SESSION_USER_KEY)).thenReturn(sampleManager);
        when(leaveService.getPendingLeaves()).thenReturn(Collections.emptyList());

        servlet.doGet(request, response);
        verify(response).setStatus(HttpServletResponse.SC_OK);
        JsonNode jsonMgr = getResponseJson();
        assertTrue(jsonMgr.get("success").asBoolean());
    }

    @Test
    @DisplayName("LeaveReviewServlet - Manager can approve leave (200), Employee forbidden (403)")
    void testLeaveReviewAuthorizationAndExecution() throws Exception {
        LeaveReviewServlet servlet = new LeaveReviewServlet(leaveService);

        // Case A: Employee attempts to review leave -> 403 Forbidden
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(WebSecurityUtil.SESSION_USER_KEY)).thenReturn(sampleEmployee);
        setRequestBody("{\"leaveId\":50,\"status\":\"APPROVED\"}");

        servlet.doPost(request, response);
        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);

        // Case B: Manager approves leave -> 200 OK
        responseWriter = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(responseWriter));
        when(session.getAttribute(WebSecurityUtil.SESSION_USER_KEY)).thenReturn(sampleManager);
        setRequestBody("{\"leaveId\":50,\"status\":\"APPROVED\"}");
        when(leaveService.reviewLeave(eq(50), eq(LeaveStatus.APPROVED), eq(sampleManager))).thenReturn(true);

        servlet.doPost(request, response);
        verify(response).setStatus(HttpServletResponse.SC_OK);
        JsonNode jsonMgr = getResponseJson();
        assertTrue(jsonMgr.get("success").asBoolean());
        assertTrue(jsonMgr.get("message").asText().contains("APPROVED"));
    }
}
