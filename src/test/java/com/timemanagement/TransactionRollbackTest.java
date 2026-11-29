package com.timemanagement;

import com.timemanagement.dao.LeaveDAO;
import com.timemanagement.dao.UserDAO;
import com.timemanagement.db.DBConnection;
import com.timemanagement.db.DBInitializer;
import com.timemanagement.exception.InsufficientLeaveException;
import com.timemanagement.exception.TimeManagementException;
import com.timemanagement.model.Employee;
import com.timemanagement.model.LeaveRequest;
import com.timemanagement.model.User;
import com.timemanagement.model.enums.LeaveStatus;
import com.timemanagement.model.enums.LeaveType;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration test verifying atomic transaction commit and rollback behavior.
 * Ensures leave deductions are rolled back on failure and never corrupt user balances.
 * Runs exclusively against employee_time_test_db.
 */
class TransactionRollbackTest {

    private static final String TEST_DB_URL = "jdbc:mysql://localhost:3306/employee_time_test_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&createDatabaseIfNotExist=true";
    private static User testUser;
    private static UserDAO userDAO;
    private static LeaveDAO leaveDAO;

    @BeforeAll
    static void setup() throws Exception {
        DBConnection.reinitializeForDatabase(TEST_DB_URL);
        DBInitializer.initializeDatabase();

        userDAO = new UserDAO();
        leaveDAO = new LeaveDAO();

        String email = "tx_test_" + System.currentTimeMillis() + "@test.com";
        User emp = new Employee(0, "Transaction Tester", email, "pass123", "IT", 20, 25.0);
        testUser = userDAO.save(emp);
    }

    @AfterAll
    static void cleanup() {
        if (testUser != null && testUser.getUserId() > 0) {
            try (Connection conn = DBConnection.getInstance().getConnection();
                 Statement stmt = conn.createStatement()) {
                stmt.executeUpdate("DELETE FROM leave_requests WHERE user_id = " + testUser.getUserId());
                stmt.executeUpdate("DELETE FROM users WHERE user_id = " + testUser.getUserId());
            } catch (Exception ignored) {}
        }
    }

    @Test
    @DisplayName("Transaction Commit: Leave approval deducts balance atomically")
    void testTransactionCommitDeductsBalance() throws Exception {
        int balanceBefore = userDAO.findById(testUser.getUserId()).get().getLeaveBalance();

        LeaveRequest req = new LeaveRequest();
        req.setUserId(testUser.getUserId());
        req.setLeaveType(LeaveType.CASUAL);
        req.setStartDate(LocalDate.now().plusDays(10));
        req.setEndDate(LocalDate.now().plusDays(12));
        req.setDaysCount(3);
        req.setReason("Transaction Test");
        req.setStatus(LeaveStatus.PENDING);

        LeaveRequest created = leaveDAO.applyLeave(req);
        assertTrue(created.getLeaveId() > 0);

        // Approve leave
        boolean approved = leaveDAO.updateStatus(created.getLeaveId(), LeaveStatus.APPROVED, 1);
        assertTrue(approved);

        // Verify balance in database is now (balanceBefore - 3)
        Optional<User> updatedUser = userDAO.findById(testUser.getUserId());
        assertTrue(updatedUser.isPresent());
        assertEquals(balanceBefore - 3, updatedUser.get().getLeaveBalance(), "Leave balance must be deducted by 3");
    }

    @Test
    @DisplayName("Duplicate Review: Approving an already approved leave is blocked and does not deduct balance")
    void testDuplicateApprovalPrevention() throws Exception {
        int requestedDays = 2;
        LeaveRequest req = new LeaveRequest();
        req.setUserId(testUser.getUserId());
        req.setLeaveType(LeaveType.CASUAL);
        req.setStartDate(LocalDate.now().plusDays(20));
        req.setEndDate(LocalDate.now().plusDays(21));
        req.setDaysCount(requestedDays);
        req.setReason("Duplicate Approval Test");
        req.setStatus(LeaveStatus.PENDING);

        LeaveRequest created = leaveDAO.applyLeave(req);
        assertTrue(created.getLeaveId() > 0, "Leave request must be created successfully");

        int initialBalance = userDAO.findById(testUser.getUserId()).get().getLeaveBalance();

        // 1. Verify first approval succeeds
        boolean firstApproval = leaveDAO.updateStatus(created.getLeaveId(), LeaveStatus.APPROVED, 1);
        assertTrue(firstApproval, "Initial approval must succeed");

        // 2. Verify balance decreases exactly by requestedDays
        int balanceAfterFirst = userDAO.findById(testUser.getUserId()).get().getLeaveBalance();
        assertEquals(initialBalance - requestedDays, balanceAfterFirst, "Balance must decrease exactly by requestedDays");

        // 3. Verify second approval throws the correct exception
        TimeManagementException ex = assertThrows(TimeManagementException.class, () -> {
            leaveDAO.updateStatus(created.getLeaveId(), LeaveStatus.APPROVED, 1);
        }, "Approving an already approved leave request must throw TimeManagementException");

        assertTrue(ex.getMessage().contains("already been reviewed"), "Message must explain leave was already reviewed");

        // 4. Verify the balance remains unchanged after duplicate approval
        int balanceAfterSecond = userDAO.findById(testUser.getUserId()).get().getLeaveBalance();
        assertEquals(balanceAfterFirst, balanceAfterSecond, "Leave balance must remain unchanged after duplicate approval attempt");
    }

    @Test
    @DisplayName("Insufficient Balance: Approval is rejected and transaction rolls back when balance is insufficient")
    void testInsufficientBalanceApprovalRollback() throws Exception {
        int currentBalance = userDAO.findById(testUser.getUserId()).get().getLeaveBalance();
        int requestedDays = currentBalance + 10;

        // Set all required LeaveRequest fields
        LeaveRequest req = new LeaveRequest();
        req.setUserId(testUser.getUserId());
        req.setLeaveType(LeaveType.VACATION);
        req.setStartDate(LocalDate.now().plusDays(30));
        req.setEndDate(LocalDate.now().plusDays(30 + requestedDays - 1));
        req.setDaysCount(requestedDays);
        req.setReason("Long Vacation Test");
        req.setStatus(LeaveStatus.PENDING);

        // Verify the leave request is created successfully
        LeaveRequest created = leaveDAO.applyLeave(req);
        assertTrue(created.getLeaveId() > 0, "Leave request must be created successfully");

        // Verify approval throws the correct InsufficientLeaveException
        InsufficientLeaveException ex = assertThrows(InsufficientLeaveException.class, () -> {
            leaveDAO.updateStatus(created.getLeaveId(), LeaveStatus.APPROVED, 1);
        }, "Approving with insufficient balance must throw InsufficientLeaveException");

        assertTrue(ex.getMessage().contains("Insufficient leave balance"), "Message must explain leave balance is insufficient");

        // Verify leave request status remains PENDING
        try (Connection conn = DBConnection.getInstance().getConnection();
             java.sql.PreparedStatement stmt = conn.prepareStatement("SELECT status FROM leave_requests WHERE leave_id = ?")) {
            stmt.setInt(1, created.getLeaveId());
            try (java.sql.ResultSet rs = stmt.executeQuery()) {
                assertTrue(rs.next(), "Leave request record must exist");
                assertEquals("PENDING", rs.getString("status"), "Leave status must remain PENDING after rollback");
            }
        }

        // Verify employee leave balance remains unchanged
        int balanceAfter = userDAO.findById(testUser.getUserId()).get().getLeaveBalance();
        assertEquals(currentBalance, balanceAfter, "Leave balance must remain unchanged after rollback");
    }

    @Test
    @DisplayName("Rejection: Rejecting a leave updates status without deducting leave balance")
    void testLeaveRejectionDoesNotDeductBalance() throws Exception {
        int balanceBefore = userDAO.findById(testUser.getUserId()).get().getLeaveBalance();

        LeaveRequest req = new LeaveRequest();
        req.setUserId(testUser.getUserId());
        req.setLeaveType(LeaveType.SICK);
        req.setStartDate(LocalDate.now().plusDays(5));
        req.setEndDate(LocalDate.now().plusDays(8)); // 4 days
        req.setDaysCount(4);
        req.setReason("Sick Leave Test");
        req.setStatus(LeaveStatus.PENDING);

        LeaveRequest created = leaveDAO.applyLeave(req);
        assertTrue(created.getLeaveId() > 0);

        // Manager rejects leave request
        boolean rejected = leaveDAO.updateStatus(created.getLeaveId(), LeaveStatus.REJECTED, 1);
        assertTrue(rejected, "Rejection must return true");

        // Verify status in DB is REJECTED
        try (Connection conn = DBConnection.getInstance().getConnection();
             java.sql.PreparedStatement stmt = conn.prepareStatement("SELECT status, reviewed_by FROM leave_requests WHERE leave_id = ?")) {
            stmt.setInt(1, created.getLeaveId());
            try (java.sql.ResultSet rs = stmt.executeQuery()) {
                assertTrue(rs.next());
                assertEquals("REJECTED", rs.getString("status"), "Leave status must be REJECTED");
                assertEquals(1, rs.getInt("reviewed_by"), "Reviewer ID must be recorded");
            }
        }

        // Verify user leave balance was NOT deducted
        int balanceAfter = userDAO.findById(testUser.getUserId()).get().getLeaveBalance();
        assertEquals(balanceBefore, balanceAfter, "Leave balance must not be deducted on rejection");

        // Attempting to review the already REJECTED request must be blocked
        assertThrows(TimeManagementException.class, () -> {
            leaveDAO.updateStatus(created.getLeaveId(), LeaveStatus.APPROVED, 1);
        }, "Reviewing an already rejected leave request must be blocked");
    }

    @Test
    @DisplayName("Transaction Rollback: Invalid leave ID triggers rollback without deducting balance")
    void testTransactionRollbackOnInvalidLeave() throws Exception {
        int balanceBefore = userDAO.findById(testUser.getUserId()).get().getLeaveBalance();

        // Updating non-existent leave ID must fail safely and rollback
        int nonExistentLeaveId = 9999999;
        boolean result = leaveDAO.updateStatus(nonExistentLeaveId, LeaveStatus.APPROVED, 1);
        assertFalse(result, "Updating non-existent leave ID must return false");

        // Verify balance remains completely unchanged
        int balanceAfter = userDAO.findById(testUser.getUserId()).get().getLeaveBalance();
        assertEquals(balanceBefore, balanceAfter, "User leave balance must remain untouched after rollback");
    }
}
