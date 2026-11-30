# 🎓 Review 2 Technical Presentation Guide & Slide Content

This document is prepared specifically for your **University Review 2 Presentation** of the **Employee Time Management System**. It contains presentation slides, architectural ASCII/Mermaid flowcharts, workflow diagrams, database transactions, security implementations, testing evidence, and screenshot capture instructions.

---

## 📑 Slide Outline Overview

| Slide # | Slide Title | Key Academic Focus |
| :--- | :--- | :--- |
| **Slide 1** | Project Overview & Review 2 Dual Architecture | Core Java Desktop + Jakarta Servlet 6.0 REST Backend |
| **Slide 2** | System Architecture Diagram | Presentation, Service, DAO, HikariCP, and MySQL Layers |
| **Slide 3** | Review 2 Technical Upgrades Summary | 10-Mark Rubric fulfillment: Servlets, Pooling, ACID, BCrypt |
| **Slide 4** | Servlet Backend & REST API Endpoints | 10 Jakarta Servlets, JSON Payloads, HTTP Status Codes |
| **Slide 5** | Authentication & Session Management Flow | Desktop `SessionManager` vs Web `HttpSession` + `SafeUserDTO` |
| **Slide 6** | Attendance Shift Tracking & Overnight Durations | `LocalDateTime`, overnight calculations, and duplicate locks |
| **Slide 7** | Leave Request & ACID Approval Workflow | Row-level locking (`FOR UPDATE`), atomic balance deduction |
| **Slide 8** | Database Architecture & HikariCP Pooling | Resource leasing (`try-with-resources`), connection pooling |
| **Slide 9** | Automated Testing Suite (JUnit 5 & Mockito) | 47/47 passing tests across unit and integration suites |
| **Slide 10** | Live Demo Instructions & Screenshot Guide | Step-by-step commands for live evaluation |

---

## 🖥 Slide 1: Project Overview & Review 2 Dual Architecture

### Bullet Points for Slide:
* **Primary System Interface**: Desktop Java Swing Application with FlatLaf Modern UI, multi-threading (`SwingWorker`, `LiveClockThread`), and desktop session management (`SessionManager`).
* **Additional Backend Component (Review 2 Rubric — 10 Marks)**: Secure Jakarta Servlet 6.0 REST backend compatible with Apache Tomcat 10.1 and Java 17.
* **Unified Business Logic**: Both presentation clients share the same core service classes (`AuthService`, `AttendanceService`, `LeaveService`), JDBC DAOs, and HikariCP connection pool without code duplication.
* **Technology Stack**:
  * **Language & Runtime**: Java 17 / OpenJDK
  * **Desktop GUI**: Java Swing, FlatLaf 3.5.1
  * **Web Backend**: Jakarta Servlet API 6.0, Apache Tomcat 10.1, Jackson JSR-310
  * **Database & Pooling**: MySQL 8.0, HikariCP 5.1.0, JDBC Transactions
  * **Security**: BCrypt salted password hashing with on-login conditional migration
  * **Testing**: JUnit 5 Jupiter, Mockito 5.11

---

## 🏗 Slide 2: System Architecture Diagram

```
+───────────────────────────────────────────────────────────────────────────────────────────────────+
│                                        PRESENTATION CLIENTS                                       │
│                                                                                                   │
│   [PRIMARY CLIENT: SWING DESKTOP]                   [ADDITIONAL BACKEND: JAKARTA SERVLETS]        │
│   • LoginFrame & MainDashboardFrame                 • 10 Jakarta Servlets (Tomcat 10.1)           │
│   • Asynchronous SwingWorker Workers                • AuthenticationFilter (/api/*)               │
│   • FlatLaf SaaS Modern UI                          • Jackson JSON Serializer (JSR-310)           │
│   • Singleton SessionManager                        • Per-Client Java HttpSession                 │
+───────────────────────────────────────────────────────────────────────────────────────────────────+
                       │                                                     │
                       ▼                                                     ▼
+───────────────────────────────────────────────────────────────────────────────────────────────────+
│                                         CORE SERVICE LAYER                                        │
│         AuthService         │        AttendanceService        │            LeaveService           │
│  • authenticate(email, pw)  • clockIn() / clockOut()          • applyLeave()                      │
│  • login() [Swing only]     • findTodayRecord()               • getPendingLeaves()                │
│  • BCrypt Verification      • Overnight shift logic           • reviewLeave() [ACID Transaction]  │
+───────────────────────────────────────────────────────────────────────────────────────────────────+
                                                  │
                                                  ▼
+───────────────────────────────────────────────────────────────────────────────────────────────────+
│                                     JDBC DAO REPOSITORY LAYER                                     │
│               UserDAO             │          AttendanceDAO          │          LeaveDAO           │
│  • On-login BCrypt migration      • Row lock: FOR UPDATE            • Row lock: FOR UPDATE        │
│  • Polymorphic User mapping       • Virtual active_shift_marker     • Atomic balance deduction    │
+───────────────────────────────────────────────────────────────────────────────────────────────────+
                                                  │
                                                  ▼ (try-with-resources Lease)
+───────────────────────────────────────────────────────────────────────────────────────────────────+
│                                     HikariCP CONNECTION POOL                                      │
│                Pool: EmployeeTimePool | Max: 10 | MinIdle: 2 | Timeout: 30,000ms                  │
│                Clean container shutdown via Web AppContextListener & Swing Hook                   │
+───────────────────────────────────────────────────────────────────────────────────────────────────+
                                                  │
                                                  ▼
+───────────────────────────────────────────────────────────────────────────────────────────────────+
│                                           MySQL DATABASE                                          │
│               users (Bcrypt)  │  attendance (Unique Active)  │  leave_requests (InnoDB)           │
+───────────────────────────────────────────────────────────────────────────────────────────────────+
```

---

## ⚡ Slide 3: Review 2 Technical Upgrades Summary

| Evaluation Criteria | Review 1 Status | Review 2 Enterprise Upgrade |
| :--- | :--- | :--- |
| **Servlet Implementation** *(10 Marks)* | None (Desktop only) | **10 Jakarta Servlets (Jakarta EE 10 / Tomcat 10.1)** with session tracking, role filters, and JSON serialization. |
| **Connection Pooling** | Shared Singleton JDBC Connection | **HikariCP 5.1.0 Connection Pool**: Thread-safe isolated leases via `try-with-resources`. |
| **Transaction ACID Isolation** | Non-isolated auto-commit | **TRANSACTION_READ_COMMITTED**: Atomic row locks (`FOR UPDATE`), rollback protection, safe state reset. |
| **Password Security** | Plain text passwords in database | **BCrypt Salted Hashes**: Adaptive cost factor 12, zero plain-text leaks, conditional on-login migration. |
| **Overnight Shifts** | Duration clamped to 0.0 hrs | **`LocalDateTime` + `clock_out_date`**: Exact multi-day calculations crossing midnight. |
| **Duplicate Shifts** | Restrictive `uq_user_date` | **Virtual Column `active_shift_marker`**: DB-enforced single active clock-in per employee. |
| **Automated Testing** | None | **47 JUnit 5 & Mockito Tests**: Isolated against `employee_time_test_db`. |

---

## 🌐 Slide 4: Servlet Backend & REST API Endpoints

### Servlet API Architecture:
* Compliant with **Jakarta EE 10 / Jakarta Servlet 6.0**.
* Packaged as a standard Web Application Archive (`employee-time-management.war`).
* Configured with both `@WebServlet` annotations and complete deployment descriptor (`web.xml`).
* Endpoints return standard HTTP status codes (`200 OK`, `201 Created`, `400 Bad Request`, `401 Unauthorized`, `403 Forbidden`, `404 Not Found`, `500 Internal Server Error`).

### Complete Endpoint Reference:
```
1.  POST  /api/login                 -> Authenticates user; binds identity to HttpSession; returns SafeUserDTO
2.  POST  /api/logout                -> Terminates HttpSession; clears authentication cookies
3.  POST  /api/attendance/clock-in   -> Clocks in authenticated employee; prevents duplicate active shifts
4.  POST  /api/attendance/clock-out  -> Clocks out active shift; computes hours worked & overtime
5.  GET   /api/attendance/today      -> Fetches today's active shift or completed record
6.  GET   /api/attendance/history    -> Retrieves chronological attendance log for caller
7.  POST  /api/leaves/apply          -> Validates balance and submits new leave request
8.  GET   /api/leaves                -> Retrieves caller's personal leave requests
9.  GET   /api/leaves/pending        -> [Manager/Admin Only] Lists pending team leave requests (403 for Employee)
10. POST  /api/leaves/review         -> [Manager/Admin Only] Atomically approves/rejects leave request
```

---

## 🔐 Slide 5: Authentication & Session Management Flow

### Request Flowchart:
```
Client Request (POST /api/login {"email": "...", "password": "..."})
         │
         ▼
LoginServlet reads JSON via JsonUtil
         │
         ▼
AuthService.authenticate(email, password)
         │
         ▼
UserDAO.authenticate():
  1. Executes parameterized SQL: SELECT * FROM users WHERE email = ?
  2. Verifies BCrypt hash: PasswordUtils.verifyPassword(plain, stored)
  3. Conditional migration: If legacy plain text, upgrades to BCrypt in DB
         │
         ▼
LoginServlet creates Web Session:
  • request.getSession(true)
  • session.setAttribute("LOGGED_IN_USER", user)
  • NOTE: Desktop SessionManager is NEVER called by Servlets
         │
         ▼
Returns SafeUserDTO (userId, name, email, role, department, leaveBalance)
  • Strict Security Invariant: Password & BCrypt hash fields are OMITTED
```

---

## ⏱ Slide 6: Attendance Shift Tracking & Overnight Durations

### Key Features:
* **Full Timestamp Tracking**: Uses `LocalDateTime` for both clock-in and clock-out to cleanly handle multi-day shifts.
* **Overnight Shift Math**:
  $$\text{Duration} = \text{ChronoUnit.MINUTES.between}(\text{clockInDateTime}, \text{clockOutDateTime})$$
  Example: Clock-in at 22:00 on Day 1, Clock-out at 06:00 on Day 2 = **8.0 hours worked**.
* **Database Mutual Exclusion**:
  ```sql
  active_shift_marker INT GENERATED ALWAYS AS (IF(clock_out IS NULL, user_id, NULL)) VIRTUAL,
  UNIQUE KEY uq_active_user_shift (active_shift_marker)
  ```
  MySQL physically rejects any second insert where `clock_out IS NULL` for the same `user_id`.

---

## 📑 Slide 7: Leave Request & ACID Approval Workflow

### Atomic Review Workflow (`LeaveDAO.updateStatus`):
```
Client (POST /api/leaves/review {"leaveId": 12, "status": "APPROVED"})
         │
         ▼
LeaveReviewServlet verifies user.canApproveLeaves() (HTTP 403 Forbidden if Employee)
         │
         ▼
LeaveDAO begins JDBC Transaction:
  1. conn.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
  2. conn.setAutoCommit(false);
  3. SELECT user_id, days_count FROM leave_requests WHERE leave_id = ? FOR UPDATE;
     (Acquires exclusive row-level lock on the leave request)
  4. UPDATE leave_requests SET status = 'APPROVED', reviewed_by = ? WHERE leave_id = ?;
  5. UPDATE users SET leave_balance = GREATEST(0, leave_balance - ?) WHERE user_id = ?;
     (Atomically deducts approved days from employee's leave balance)
  6. conn.commit();
     (Commits both updates atomically; autoCommit restored in finally block)
```

---

## 🧪 Slide 8: Automated Testing Suite & Verification

### Test Breakdown (47/47 Passed):
* **Core Business Logic & Concurrency (28 tests)**:
  * `ConcurrentClockInTest`: 5 concurrent threads attempting simultaneous clock-in.
  * `ConnectionPoolConcurrencyTest`: 20 concurrent threads leasing pooled connections.
  * `TransactionRollbackTest`: Verifies atomic commit and rollback protection.
  * `OvernightShiftTest`: Standard shifts, overnight shifts crossing midnight, overtime calculation, invalid clock-out rejection.
  * `PasswordSecurityTest`: BCrypt formatting, salt uniqueness, verification, conditional migration.
  * `LiveDatabaseIntegrationTest`: End-to-end integration with `employee_time_test_db`.
* **Jakarta Servlet Backend (19 tests)**:
  * `ServletUnitTest (16 tests)`: Unit tests with Mockito covering status codes, session management, authorization, duplicate punch prevention, and safe DTOs.
  * `ServletIntegrationTest (3 tests)`: End-to-end live testing of servlets with MySQL `employee_time_test_db`.

---

## 📸 Slide 9: Screenshot Capture Instructions

Follow these steps to capture real screenshots for your presentation slides:

### 1. Primary Desktop Swing Application:
```bash
# Terminal 1: Run the Desktop GUI
./run.sh
```
* **Screenshot 1 — Login Window**: Capture `LoginFrame` showing the modern card design, input fields, and 1-Click Demo autofill buttons.
* **Screenshot 2 — Employee Dashboard**: Log in as `employee@company.com` / `employee123`. Capture the active clock card, punch-in button, and leave application table.
* **Screenshot 3 — Manager Dashboard**: Log in as `manager@company.com` / `manager123`. Capture the pending leave approvals table with Approve/Reject buttons.

### 2. Servlet Backend (Tomcat 10.1 & cURL / Postman):
```bash
# Package WAR
mvn clean package

# Verify WAR exists in target/
ls -lh target/employee-time-management.war
```
* **Screenshot 4 — Successful Login API**:
  ```bash
  curl -i -X POST http://localhost:8080/employee-time-management/api/login \
    -H "Content-Type: application/json" \
    -c cookies.txt \
    -d '{"email":"employee@company.com","password":"employee123"}'
  ```
  Capture the terminal/Postman response displaying HTTP 200 OK and `SafeUserDTO` without password hashes.

* **Screenshot 5 — Clock-In API & Duplicate Prevention**:
  ```bash
  # First punch
  curl -i -X POST http://localhost:8080/employee-time-management/api/attendance/clock-in \
    -H "Content-Type: application/json" \
    -b cookies.txt \
    -d '{"notes":"Morning shift"}'

  # Immediate second punch (demonstrating duplicate prevention)
  curl -i -X POST http://localhost:8080/employee-time-management/api/attendance/clock-in \
    -H "Content-Type: application/json" \
    -b cookies.txt \
    -d '{"notes":"Duplicate shift"}'
  ```
  Capture the HTTP 400 Bad Request error showing duplicate active shift prevention.

* **Screenshot 6 — Role Authorization Enforcement (HTTP 403 Forbidden)**:
  ```bash
  curl -i -X GET http://localhost:8080/employee-time-management/api/leaves/pending \
    -b cookies.txt
  ```
  Capture the HTTP 403 Forbidden response proving standard employees cannot view pending leave requests.

* **Screenshot 7 — Maven Test Suite Report**:
  ```bash
  mvn test
  ```
  Capture the terminal output displaying `Tests run: 47, Failures: 0, Errors: 0, Skipped: 0` and `BUILD SUCCESS`.
