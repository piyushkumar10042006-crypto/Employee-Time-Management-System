package com.timemanagement.dao;

import com.timemanagement.db.DBConnection;
import com.timemanagement.exception.DatabaseOperationException;
import com.timemanagement.exception.InsufficientLeaveException;
import com.timemanagement.exception.TimeManagementException;
import com.timemanagement.model.LeaveRequest;
import com.timemanagement.model.enums.LeaveStatus;
import com.timemanagement.model.enums.LeaveType;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object for Leave Requests using robust JDBC transactions.
 * Manages atomic leave approval and balance deduction with TRANSACTION_READ_COMMITTED
 * isolation and clean try-with-resources connection leasing.
 */
public class LeaveDAO {

    public LeaveRequest applyLeave(LeaveRequest req) throws DatabaseOperationException {
        String sql = "INSERT INTO leave_requests (user_id, leave_type, start_date, end_date, days_count, reason, status) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setInt(1, req.getUserId());
            stmt.setString(2, req.getLeaveType().name());
            stmt.setDate(3, Date.valueOf(req.getStartDate()));
            stmt.setDate(4, Date.valueOf(req.getEndDate()));
            stmt.setInt(5, req.getDaysCount());
            stmt.setString(6, req.getReason());
            stmt.setString(7, req.getStatus().name());

            stmt.executeUpdate();
            try (ResultSet rs = stmt.getGeneratedKeys()) {
                if (rs.next()) {
                    req.setLeaveId(rs.getInt(1));
                }
            }
            return req;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Error applying for leave: " + ex.getMessage(), ex);
        }
    }

    public List<LeaveRequest> findByUserId(int userId) throws DatabaseOperationException {
        List<LeaveRequest> list = new ArrayList<>();
        String sql = "SELECT l.*, u.name as user_name FROM leave_requests l " +
                     "JOIN users u ON l.user_id = u.user_id " +
                     "WHERE l.user_id = ? ORDER BY l.applied_at DESC";

        try (Connection conn = DBConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRowToLeave(rs));
                }
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Error fetching user leaves: " + ex.getMessage(), ex);
        }
        return list;
    }

    public List<LeaveRequest> findAllPending() throws DatabaseOperationException {
        List<LeaveRequest> list = new ArrayList<>();
        String sql = "SELECT l.*, u.name as user_name FROM leave_requests l " +
                     "JOIN users u ON l.user_id = u.user_id " +
                     "WHERE l.status = 'PENDING' ORDER BY l.applied_at ASC";

        try (Connection conn = DBConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                list.add(mapRowToLeave(rs));
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Error fetching pending leaves: " + ex.getMessage(), ex);
        }
        return list;
    }

    /**
     * Updates leave status. Implements an ACID transaction with TRANSACTION_READ_COMMITTED isolation:
     * 1. Locks the leave request with SELECT ... FOR UPDATE and reads user_id, days_count, and status.
     * 2. Allows review only when current status is PENDING.
     * 3. When approving, locks the corresponding user row (SELECT ... FOR UPDATE) and checks leave_balance.
     * 4. If leave_balance is insufficient, throws InsufficientLeaveException and rolls back.
     * 5. Updates leave status and reviewed_by.
     * 6. When approved, deducts requested days exactly once (leave_balance = leave_balance - ?).
     * 7. Commits both updates together.
     * 8. Rolls back on every failure.
     * 9. Safely restores original autoCommit and transaction isolation before returning connection to pool.
     */
    public boolean updateStatus(int leaveId, LeaveStatus newStatus, int reviewerId) throws TimeManagementException {
        if (newStatus == null || (newStatus != LeaveStatus.APPROVED && newStatus != LeaveStatus.REJECTED)) {
            throw new TimeManagementException("Invalid review decision: Status must be either APPROVED or REJECTED.");
        }

        String selectLeaveSql = "SELECT user_id, days_count, status FROM leave_requests WHERE leave_id = ? FOR UPDATE";
        String selectUserSql = "SELECT leave_balance FROM users WHERE user_id = ? FOR UPDATE";
        String updateLeaveSql = "UPDATE leave_requests SET status = ?, reviewed_by = ? WHERE leave_id = ?";
        String deductSql = "UPDATE users SET leave_balance = leave_balance - ? WHERE user_id = ?";

        try (Connection conn = DBConnection.getInstance().getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            int originalIsolation = conn.getTransactionIsolation();

            try {
                conn.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
                conn.setAutoCommit(false); // Begin SQL Transaction

                // 1. Lock leave request row and read user_id, days_count, and status
                int userId = 0;
                int daysCount = 0;
                LeaveStatus currentStatus = null;

                try (PreparedStatement selLeaveStmt = conn.prepareStatement(selectLeaveSql)) {
                    selLeaveStmt.setInt(1, leaveId);
                    try (ResultSet rs = selLeaveStmt.executeQuery()) {
                        if (rs.next()) {
                            userId = rs.getInt("user_id");
                            daysCount = rs.getInt("days_count");
                            currentStatus = LeaveStatus.valueOf(rs.getString("status"));
                        } else {
                            conn.rollback();
                            return false; // Leave request record not found
                        }
                    }
                }

                // 2. Allow review only when status is PENDING
                if (currentStatus != LeaveStatus.PENDING) {
                    conn.rollback();
                    throw new TimeManagementException(String.format(
                            "Cannot review leave request #%d: it has already been reviewed (current status: %s).",
                            leaveId, currentStatus));
                }

                // 3. When approving, lock corresponding user row and verify sufficient balance
                if (newStatus == LeaveStatus.APPROVED) {
                    int currentBalance = 0;
                    try (PreparedStatement selUserStmt = conn.prepareStatement(selectUserSql)) {
                        selUserStmt.setInt(1, userId);
                        try (ResultSet rs = selUserStmt.executeQuery()) {
                            if (rs.next()) {
                                currentBalance = rs.getInt("leave_balance");
                            } else {
                                conn.rollback();
                                throw new DatabaseOperationException("Associated employee user #" + userId + " not found.");
                            }
                        }
                    }

                    if (currentBalance < daysCount) {
                        conn.rollback();
                        throw new InsufficientLeaveException(String.format(
                                "Insufficient leave balance! Employee has %d day(s) available, but request requires %d day(s).",
                                currentBalance, daysCount));
                    }
                }

                // 4. Update leave request status and reviewer
                try (PreparedStatement updStmt = conn.prepareStatement(updateLeaveSql)) {
                    updStmt.setString(1, newStatus.name());
                    updStmt.setInt(2, reviewerId);
                    updStmt.setInt(3, leaveId);
                    int rowsUpdated = updStmt.executeUpdate();
                    if (rowsUpdated == 0) {
                        conn.rollback();
                        return false;
                    }
                }

                // 5. When approved, deduct requested days exactly once
                if (newStatus == LeaveStatus.APPROVED) {
                    try (PreparedStatement deductStmt = conn.prepareStatement(deductSql)) {
                        deductStmt.setInt(1, daysCount);
                        deductStmt.setInt(2, userId);
                        int rowsDeducted = deductStmt.executeUpdate();
                        if (rowsDeducted == 0) {
                            conn.rollback();
                            throw new DatabaseOperationException("Failed to update leave balance for user #" + userId);
                        }
                    }
                }

                conn.commit(); // Atomic commit of both updates
                return true;
            } catch (SQLException ex) {
                try {
                    conn.rollback();
                } catch (SQLException ignored) {}
                throw new DatabaseOperationException("Transaction failed while updating leave status: " + ex.getMessage(), ex);
            } catch (TimeManagementException ex) {
                try {
                    conn.rollback();
                } catch (SQLException ignored) {}
                throw ex;
            } catch (Exception ex) {
                try {
                    conn.rollback();
                } catch (SQLException ignored) {}
                throw new DatabaseOperationException("Unexpected error during leave review transaction: " + ex.getMessage(), ex);
            } finally {
                try {
                    conn.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {}
                try {
                    conn.setTransactionIsolation(originalIsolation);
                } catch (SQLException ignored) {}
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Database connection error: " + ex.getMessage(), ex);
        }
    }

    private LeaveRequest mapRowToLeave(ResultSet rs) throws SQLException {
        int leaveId = rs.getInt("leave_id");
        int userId = rs.getInt("user_id");
        String userName = rs.getString("user_name");
        LeaveType type = LeaveType.valueOf(rs.getString("leave_type"));
        java.time.LocalDate start = rs.getDate("start_date").toLocalDate();
        java.time.LocalDate end = rs.getDate("end_date").toLocalDate();
        int days = rs.getInt("days_count");
        String reason = rs.getString("reason");
        LeaveStatus status = LeaveStatus.valueOf(rs.getString("status"));
        Integer reviewer = rs.getObject("reviewed_by") != null ? rs.getInt("reviewed_by") : null;
        Timestamp ts = rs.getTimestamp("applied_at");
        LocalDateTime appliedAt = ts != null ? ts.toLocalDateTime() : LocalDateTime.now();

        LeaveRequest req = new LeaveRequest(leaveId, userId, type, start, end, days, reason, status, reviewer, appliedAt);
        req.setUserName(userName);
        return req;
    }
}
