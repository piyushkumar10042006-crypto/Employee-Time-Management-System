package com.timemanagement.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.timemanagement.db.DBConnection;
import com.timemanagement.db.DBInitializer;
import com.timemanagement.model.User;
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
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.*;

/**
 * End-to-end Integration Test for Servlet Backend against the isolated test database.
 *
 * SAFETY INVARIANTS:
 * 1. Strictly targets 'employee_time_test_db'. Never touches 'employee_time_db'.
 * 2. Uses real DAOs, real HikariCP pool, real transactions, and real Servlet instances.
 * 3. Tracks and cleans up all generated records.
 */
public class ServletIntegrationTest {

    private static final String TEST_DB_URL = "jdbc:mysql://localhost:3306/employee_time_test_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&createDatabaseIfNotExist=true";

    private static final List<Integer> createdAttendanceIds = new ArrayList<>();
    private static final List<Integer> createdLeaveIds = new ArrayList<>();

    @BeforeAll
    static void setUpAll() throws Exception {
        DBConnection.reinitializeForDatabase(TEST_DB_URL);
        DBInitializer.initializeDatabase();
        try (Connection conn = DBConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement("UPDATE users SET leave_balance = 20 WHERE email = 'employee@company.com'")) {
            stmt.executeUpdate();
        }
    }

    @AfterAll
    static void tearDownAll() {
        try (Connection conn = DBConnection.getInstance().getConnection()) {
            for (int attId : createdAttendanceIds) {
                try (PreparedStatement stmt = conn.prepareStatement("DELETE FROM attendance WHERE record_id = ?")) {
                    stmt.setInt(1, attId);
                    stmt.executeUpdate();
                }
            }
            for (int leaveId : createdLeaveIds) {
                try (PreparedStatement stmt = conn.prepareStatement("DELETE FROM leave_requests WHERE leave_id = ?")) {
                    stmt.setInt(1, leaveId);
                    stmt.executeUpdate();
                }
            }
            // Restore employee leave balance to 20
            try (PreparedStatement stmt = conn.prepareStatement("UPDATE users SET leave_balance = 20 WHERE email = 'employee@company.com'")) {
                stmt.executeUpdate();
            }
        } catch (Exception ignored) {
        }
    }

    /**
     * Creates a mock HTTP session backed by an in-memory Map.
     */
    private HttpSession createMockSession() {
        HttpSession session = mock(HttpSession.class);
        Map<String, Object> attributes = new HashMap<>();

        doAnswer(invocation -> {
            String key = invocation.getArgument(0);
            Object value = invocation.getArgument(1);
            attributes.put(key, value);
            return null;
        }).when(session).setAttribute(anyString(), any());

        doAnswer(invocation -> {
            String key = invocation.getArgument(0);
            return attributes.get(key);
        }).when(session).getAttribute(anyString());

        doAnswer(invocation -> {
            attributes.clear();
            return null;
        }).when(session).invalidate();

        return session;
    }

    private HttpServletRequest createMockRequest(String jsonBody, HttpSession session) throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        if (jsonBody != null) {
            when(req.getReader()).thenReturn(new BufferedReader(new StringReader(jsonBody)));
        }
        when(req.getSession(anyBoolean())).thenReturn(session);
        when(req.getSession()).thenReturn(session);
        return req;
    }

    private HttpServletResponse createMockResponse(StringWriter out) throws Exception {
        HttpServletResponse resp = mock(HttpServletResponse.class);
        when(resp.getWriter()).thenReturn(new PrintWriter(out));
        return resp;
    }

    @Test
    @DisplayName("Servlet E2E: Login, SafeUser DTO, and Session Lifecycle")
    void testLiveServletAuthentication() throws Exception {
        LoginServlet loginServlet = new LoginServlet();
        LogoutServlet logoutServlet = new LogoutServlet();
        HttpSession session = createMockSession();

        // 1. Valid Employee Login
        StringWriter out = new StringWriter();
        HttpServletRequest req = createMockRequest("{\"email\":\"employee@company.com\",\"password\":\"employee123\"}", session);
        HttpServletResponse resp = createMockResponse(out);

        loginServlet.doPost(req, resp);
        verify(resp).setStatus(HttpServletResponse.SC_OK);

        JsonNode json = JsonUtil.getMapper().readTree(out.toString());
        assertTrue(json.get("success").asBoolean());
        assertEquals("Alex Morgan", json.get("data").get("name").asText());
        assertEquals("Standard Employee", json.get("data").get("roleBadge").asText());
        assertEquals("employee@company.com", json.get("data").get("email").asText());
        assertEquals("EMPLOYEE", json.get("data").get("role").asText());
        assertNull(json.get("data").get("password"), "Password field must never be serialized");
        assertFalse(out.toString().contains("$2a$"), "Bcrypt hash must never appear in response");

        // Verify session binding
        User sessionUser = (User) session.getAttribute(WebSecurityUtil.SESSION_USER_KEY);
        assertNotNull(sessionUser, "Authenticated user must be bound to HttpSession");
        assertEquals("employee@company.com", sessionUser.getEmail());

        // 2. Invalid Login
        StringWriter failOut = new StringWriter();
        HttpServletRequest failReq = createMockRequest("{\"email\":\"employee@company.com\",\"password\":\"wrongpw\"}", session);
        HttpServletResponse failResp = createMockResponse(failOut);

        loginServlet.doPost(failReq, failResp);
        verify(failResp).setStatus(HttpServletResponse.SC_UNAUTHORIZED);

        // 3. Logout
        StringWriter logoutOut = new StringWriter();
        HttpServletRequest logoutReq = createMockRequest(null, session);
        HttpServletResponse logoutResp = createMockResponse(logoutOut);

        logoutServlet.doPost(logoutReq, logoutResp);
        verify(logoutResp).setStatus(HttpServletResponse.SC_OK);
        assertNull(session.getAttribute(WebSecurityUtil.SESSION_USER_KEY), "Session must be invalidated on logout");
    }

    @Test
    @DisplayName("Servlet E2E: Clock-In, Duplicate Prevention, Today's Record, and Clock-Out")
    void testLiveAttendanceFlow() throws Exception {
        LoginServlet loginServlet = new LoginServlet();
        AttendanceClockInServlet clockInServlet = new AttendanceClockInServlet();
        AttendanceTodayServlet todayServlet = new AttendanceTodayServlet();
        AttendanceClockOutServlet clockOutServlet = new AttendanceClockOutServlet();
        AttendanceHistoryServlet historyServlet = new AttendanceHistoryServlet();

        HttpSession session = createMockSession();

        // Login employee
        StringWriter loginOut = new StringWriter();
        loginServlet.doPost(createMockRequest("{\"email\":\"employee@company.com\",\"password\":\"employee123\"}", session),
                createMockResponse(loginOut));

        // 1. Clock In
        StringWriter inOut = new StringWriter();
        clockInServlet.doPost(createMockRequest("{\"notes\":\"Servlet E2E Test Shift\"}", session), createMockResponse(inOut));

        JsonNode inJson = JsonUtil.getMapper().readTree(inOut.toString());
        assertTrue(inJson.get("success").asBoolean(), "Clock-in must succeed: " + inOut);
        int recordId = inJson.get("data").get("recordId").asInt();
        assertTrue(recordId > 0);
        createdAttendanceIds.add(recordId);

        // 2. Duplicate Clock In (Must fail with 400 Bad Request)
        StringWriter dupOut = new StringWriter();
        HttpServletResponse dupResp = createMockResponse(dupOut);
        clockInServlet.doPost(createMockRequest("{\"notes\":\"Duplicate attempt\"}", session), dupResp);
        verify(dupResp).setStatus(HttpServletResponse.SC_BAD_REQUEST);

        // 3. View Today's Record
        StringWriter todayOut = new StringWriter();
        todayServlet.doGet(createMockRequest(null, session), createMockResponse(todayOut));
        JsonNode todayJson = JsonUtil.getMapper().readTree(todayOut.toString());
        assertTrue(todayJson.get("success").asBoolean());
        assertEquals(recordId, todayJson.get("data").get("recordId").asInt());

        // 4. Clock Out
        StringWriter outOut = new StringWriter();
        clockOutServlet.doPost(createMockRequest("{}", session), createMockResponse(outOut));
        JsonNode outJson = JsonUtil.getMapper().readTree(outOut.toString());
        assertTrue(outJson.get("success").asBoolean(), "Clock-out must succeed: " + outOut);

        // 5. History
        StringWriter histOut = new StringWriter();
        historyServlet.doGet(createMockRequest(null, session), createMockResponse(histOut));
        JsonNode histJson = JsonUtil.getMapper().readTree(histOut.toString());
        assertTrue(histJson.get("success").asBoolean());
        assertTrue(histJson.get("data").isArray());
    }

    @Test
    @DisplayName("Servlet E2E: Leave Application, Role Authorization, and Manager Review")
    void testLiveLeaveWorkflow() throws Exception {
        LoginServlet loginServlet = new LoginServlet();
        LeaveApplyServlet applyServlet = new LeaveApplyServlet();
        LeaveListServlet listServlet = new LeaveListServlet();
        LeavePendingServlet pendingServlet = new LeavePendingServlet();
        LeaveReviewServlet reviewServlet = new LeaveReviewServlet();

        HttpSession empSession = createMockSession();
        HttpSession mgrSession = createMockSession();

        // 1. Employee Login
        loginServlet.doPost(createMockRequest("{\"email\":\"employee@company.com\",\"password\":\"employee123\"}", empSession),
                createMockResponse(new StringWriter()));

        // 2. Manager Login
        loginServlet.doPost(createMockRequest("{\"email\":\"manager@company.com\",\"password\":\"manager123\"}", mgrSession),
                createMockResponse(new StringWriter()));

        // 3. Employee applies for leave
        LocalDate start = LocalDate.now().plusDays(10);
        LocalDate end = LocalDate.now().plusDays(12); // 3 days
        String applyPayload = String.format("{\"leaveType\":\"CASUAL\",\"startDate\":\"%s\",\"endDate\":\"%s\",\"reason\":\"Family Event\"}", start, end);

        StringWriter applyOut = new StringWriter();
        HttpServletResponse applyResp = createMockResponse(applyOut);
        applyServlet.doPost(createMockRequest(applyPayload, empSession), applyResp);
        verify(applyResp).setStatus(HttpServletResponse.SC_CREATED);

        JsonNode applyJson = JsonUtil.getMapper().readTree(applyOut.toString());
        int leaveId = applyJson.get("data").get("leaveId").asInt();
        assertTrue(leaveId > 0);
        createdLeaveIds.add(leaveId);

        // 4. Employee attempts to view pending leaves -> HTTP 403 Forbidden
        StringWriter empPendingOut = new StringWriter();
        HttpServletResponse empPendingResp = createMockResponse(empPendingOut);
        pendingServlet.doGet(createMockRequest(null, empSession), empPendingResp);
        verify(empPendingResp).setStatus(HttpServletResponse.SC_FORBIDDEN);

        // 5. Employee attempts to review leave -> HTTP 403 Forbidden
        StringWriter empReviewOut = new StringWriter();
        HttpServletResponse empReviewResp = createMockResponse(empReviewOut);
        reviewServlet.doPost(createMockRequest(String.format("{\"leaveId\":%d,\"status\":\"APPROVED\"}", leaveId), empSession), empReviewResp);
        verify(empReviewResp).setStatus(HttpServletResponse.SC_FORBIDDEN);

        // 6. Manager views pending leaves -> HTTP 200 OK
        StringWriter mgrPendingOut = new StringWriter();
        HttpServletResponse mgrPendingResp = createMockResponse(mgrPendingOut);
        pendingServlet.doGet(createMockRequest(null, mgrSession), mgrPendingResp);
        verify(mgrPendingResp).setStatus(HttpServletResponse.SC_OK);

        // 7. Manager approves leave -> HTTP 200 OK
        StringWriter mgrReviewOut = new StringWriter();
        HttpServletResponse mgrReviewResp = createMockResponse(mgrReviewOut);
        reviewServlet.doPost(createMockRequest(String.format("{\"leaveId\":%d,\"status\":\"APPROVED\"}", leaveId), mgrSession), mgrReviewResp);
        verify(mgrReviewResp).setStatus(HttpServletResponse.SC_OK);

        // 8. Verify database state
        try (Connection conn = DBConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT status, reviewed_by FROM leave_requests WHERE leave_id = ?")) {
            stmt.setInt(1, leaveId);
            try (ResultSet rs = stmt.executeQuery()) {
                assertTrue(rs.next());
                assertEquals("APPROVED", rs.getString("status"));
                assertEquals(2, rs.getInt("reviewed_by")); // manager_id is 2 in seed_data
            }
        }
    }
}
