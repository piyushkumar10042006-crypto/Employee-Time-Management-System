# ⚡ Employee Time Management System

[![Java](https://img.shields.io/badge/Java-17%2F21%2B-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Database](https://img.shields.io/badge/MySQL-8.0%2B-4479A1?style=for-the-badge&logo=mysql&logoColor=white)](https://www.mysql.com/)
[![Connection Pool](https://img.shields.io/badge/HikariCP-5.1.0-orange?style=for-the-badge)](https://github.com/brettwooldridge/HikariCP)
[![Security](https://img.shields.io/badge/Password-BCrypt%20Salted-red?style=for-the-badge)](https://www.mindrot.org/projects/jBCrypt/)
[![UI](https://img.shields.io/badge/Swing-FlatLaf%203.5-007ACC?style=for-the-badge&logo=java&logoColor=white)](https://www.formdev.com/flatlaf/)
[![Tests](https://img.shields.io/badge/JUnit-5%20Jupiter-25A162?style=for-the-badge&logo=junit5&logoColor=white)](#automated-testing-suite)
[![Jakarta EE](https://img.shields.io/badge/Jakarta%20EE-10%20%2F%20Tomcat%2010.1-red?style=for-the-badge&logo=apachetomcat&logoColor=white)](#-servlet-backend-architecture-apache-tomcat-101)

> **Academic Project — University Review 2 Technical Upgrade**
> A dual-architecture enterprise system featuring the **primary Java Swing desktop application** (FlatLaf, multithreading, HikariCP, BCrypt, JDBC transactions) alongside a secure **Jakarta Servlet 6.0 REST backend** (Tomcat 10.1 compatible) exposing secure JSON APIs with session-based authentication and role-based access control.

---

## 📋 Table of Contents
- [Project Overview](#project-overview)
- [Dual Architecture Overview](#dual-architecture-overview)
- [Review 2 Architectural Improvements](#review-2-architectural-improvements)
- [Servlet Backend Architecture (Apache Tomcat 10.1)](#-servlet-backend-architecture-apache-tomcat-101)
- [REST API Endpoint Reference](#-rest-api-endpoint-reference)
- [Core Features & Shift Workflows](#core-features--shift-workflows)
- [Database Schema & Migration Strategy](#database-schema--migration-strategy)
- [Connection Pooling & Transaction Design](#connection-pooling--transaction-design)
- [Password Security & BCrypt Migration](#password-security--bcrypt-migration)
- [Automated Testing Suite (JUnit 5)](#automated-testing-suite)
- [How to Run (Desktop Swing & Tomcat Backend)](#how-to-run)
- [Demo Credentials](#demo-credentials)
- [Review 2 Presentation Guide](#review-2-presentation-guide)

---

## 🎯 Project Overview

The **Employee Time Management System** eliminates manual logbooks by providing a secure desktop interface for:
1. Recording real-time employee check-in and check-out timestamps with active shift detection.
2. Accurately tracking standard and **overnight shifts crossing midnight** using Gregorian `LocalDateTime`.
3. Preventing concurrent duplicate clock-ins at the **database constraint and transaction level**.
4. Securing credentials using **adaptive BCrypt hashing** with seamless, conditional on-login migration.
5. Managing multi-threaded database access using a **HikariCP Connection Pool** with isolated leases.
6. Enforcing **ACID transaction boundaries** (`TRANSACTION_READ_COMMITTED`) and clean state restoration.
7. Managing leave requests with automated balance deduction and rollback protection on failure.

---

## 🚀 Review 2 Architectural Improvements

Following Review 1 faculty feedback (scored 30 marks), the system underwent rigorous architectural hardening:

| Faculty Review Feedback | Review 1 Status | Review 2 Enterprise Implementation |
| :--- | :--- | :--- |
| **Database Connection Architecture** | Shared Singleton returning a single physical JDBC `Connection` across all background threads. | **HikariCP 5.1.0 Connection Pool**: Every DAO operation leases its own connection via `try-with-resources`. Never shares connections between threads. |
| **Transaction Isolation & State** | Transactions executed on shared connection; no explicit isolation level set. | **Isolated Transactions**: Set `Connection.TRANSACTION_READ_COMMITTED`, `setAutoCommit(false)`, `commit()`, and `rollback()` with safe `autoCommit` restoration in `finally`. |
| **Password Security** | Plain-text passwords in database (`admin123`, `manager123`, `employee123`). | **BCrypt Salted Hashing**: Adaptive cost factor 12. Constant-time verification. Transparent conditional on-login migration preventing race conditions. |
| **Credential Management** | Hardcoded passwords in properties file. | **12-Factor App Security**: Environment variable overrides (`DB_URL`, `DB_USER`, `DB_PASSWORD`), `.gitignore` protection, and clean `db.properties.example` template. |
| **Overnight Shift Handling** | `Duration.between` on `LocalTime` yielded negative durations clamped to `0.0 hrs`. Clock-out failed the next day. | **`LocalDateTime` + `clock_out_date`**: Persists actual clock-in and clock-out dates. Calculates durations and overtime accurately across midnight. Rejects invalid timestamps. |
| **Duplicate Clock-In Prevention** | Checked calendar date only; threw raw SQL error 1062 due to restrictive `uq_user_date`. | **Database-Level Mutual Exclusion**: Virtual column `active_shift_marker` with `UNIQUE KEY uq_active_user_shift` physically guarantees at most ONE open shift per employee. Dropped restrictive `uq_user_date`. |
| **Automated Test Coverage** | Manual `main` runner scripts only. | **JUnit 5 Suite (47 Automated Tests)**: Standardized `mvn test` covering unit and integration testing of core business logic, multithreading, and all Jakarta Servlets. |
| **Servlet Implementation (10 Marks)** | Desktop GUI only; no web or remote API tier. | **Jakarta Servlet 6.0 REST Backend**: Fully compatible with Apache Tomcat 10.1 & Java 17. 10 REST endpoints, session-based auth (`HttpSession`), role authorization, safe DTOs without leaking hashes. |

---

## 🏛 Dual Architecture Overview

The system is engineered as a **dual-interface enterprise application**:
1. **Primary Interface — Java Swing Desktop Application**: Rich desktop GUI featuring FlatLaf SaaS styling, asynchronous worker threads (`SwingWorker`), real-time status badges, and single-user synchronized desktop session management (`SessionManager`).
2. **Additional Backend Component — Jakarta Servlet REST API**: Standardized Jakarta EE 10 / Servlet 6.0 backend deployable to **Apache Tomcat 10.1**. Provides multi-client HTTP session tracking (`HttpSession`), role-based access control, safe JSON serialization (Jackson JSR-310), and complete separation from desktop session state.

Both presentation clients share the same core business services, JDBC DAOs, and HikariCP connection pool without redundant logic or data divergence.

```
+─────────────────────────────────────────────+       +─────────────────────────────────────────────+
│     PRIMARY: JAVA SWING DESKTOP CLIENT      │       │     ADDITIONAL: JAKARTA SERVLET BACKEND     │
│  LoginFrame | MainDashboardFrame | FlatLaf  │       │   Tomcat 10.1 | Jakarta Servlet 6.0 | DTOs  │
│      (Desktop SessionManager.login())       │       │       (Per-Client Java HttpSession)         │
+─────────────────────────────────────────────+       +─────────────────────────────────────────────+
                       │                                                     │
                       ▼                                                     ▼
+───────────────────────────────────────────────────────────────────────────────────────────────────+
│                                        CORE SERVICE LAYER                                         │
│       AuthService        │       AttendanceService       │              LeaveService              │
│ (authenticate & login)   │    (Multi-Day Shift Rules)    │        (ACID Leave Approvals)          │
+───────────────────────────────────────────────────────────────────────────────────────────────────+
                                                  │
                                                  ▼
+───────────────────────────────────────────────────────────────────────────────────────────────────+
│                                     JDBC DAO REPOSITORY LAYER                                     │
│               UserDAO             │          AttendanceDAO          │          LeaveDAO           │
│        (BCrypt On-Login Hash)     │      (Active Shift Lock)        │     (Row-Level Lock FOR UP) │
+───────────────────────────────────────────────────────────────────────────────────────────────────+
                                                  │
                                                  ▼ (try-with-resources Lease)
+───────────────────────────────────────────────────────────────────────────────────────────────────+
│                                     HikariCP CONNECTION POOL                                      │
│                      PoolName: EmployeeTimePool | Max: 10 | MinIdle: 2                            │
│                 Clean shutdown via Swing WindowListener & Web AppContextListener                  │
+───────────────────────────────────────────────────────────────────────────────────────────────────+
                                                  │
                                                  ▼
+───────────────────────────────────────────────────────────────────────────────────────────────────+
│                                           MySQL DATABASE                                          │
│                    employee_time_db (Live)  │  employee_time_test_db (Tests)                      │
+───────────────────────────────────────────────────────────────────────────────────────────────────+
```

---

## 🌐 Servlet Backend Architecture (Apache Tomcat 10.1)

The Servlet component addresses the Review 2 rubric (**Servlet Implementation — 10 marks**).

### Key Architectural Characteristics
- **Jakarta EE 10 / Servlet 6.0**: Uses standard `jakarta.servlet.*` annotations (`@WebServlet`, `@WebFilter`, `@WebListener`) and web descriptor configuration (`src/main/webapp/WEB-INF/web.xml`).
- **Session-Based Authentication (`HttpSession`)**: Unlike the desktop app which uses the Singleton `SessionManager`, the web backend leverages individual HTTP sessions (`req.getSession(true)`). Each web client receives a secure, HttpOnly session cookie (`JSESSIONID`).
- **Strict Data Sanitization (`SafeUserDTO`)**: User passwords and BCrypt hashes are strictly excluded from API responses. The API returns only: `userId`, `name`, `email`, `role`, `department`, `leaveBalance`, and `roleBadge`.
- **Role-Based Authorization**: Protected endpoints verify user identity via `AuthenticationFilter`. Manager-only endpoints (`/api/leaves/pending`, `/api/leaves/review`) strictly enforce `user.canApproveLeaves()` and return `403 Forbidden` for non-manager employees.
- **Graceful Lifecycle Management (`AppContextListener`)**: Implements `ServletContextListener` to verify pool initialization on startup and properly invoke `DBConnection.getInstance().closePool()` on context shutdown.

---

## 📡 REST API Endpoint Reference

| HTTP Method | Endpoint | Description | Role Required | Request Body | Status Codes |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/login` | Authenticate user & create session | Public | `{"email": "...", "password": "..."}` | `200 OK`, `400 Bad Request`, `401 Unauthorized` |
| `POST` | `/api/logout` | Terminate session & invalidate cookie | Authenticated | None | `200 OK` |
| `POST` | `/api/attendance/clock-in` | Punch clock-in timestamp | Authenticated | `{"notes": "...", "clockInTime": "..."}` (optional) | `201 Created`, `400 Bad Request`, `401 Unauthorized` |
| `POST` | `/api/attendance/clock-out` | Punch clock-out & calculate hours | Authenticated | `{"clockOutTime": "..."}` (optional) | `200 OK`, `400 Bad Request`, `401 Unauthorized` |
| `GET` | `/api/attendance/today` | View today's active/completed record | Authenticated | None | `200 OK`, `401 Unauthorized` |
| `GET` | `/api/attendance/history` | View personal attendance log | Authenticated | None | `200 OK`, `401 Unauthorized` |
| `POST` | `/api/leaves/apply` | Submit time-off request | Authenticated | `{"leaveType": "...", "startDate": "...", "endDate": "...", "reason": "..."}` | `201 Created`, `400 Bad Request`, `401 Unauthorized` |
| `GET` | `/api/leaves` | View personal leave requests | Authenticated | None | `200 OK`, `401 Unauthorized` |
| `GET` | `/api/leaves/pending` | View all pending team leave requests | Manager, Admin | None | `200 OK`, `401 Unauthorized`, `403 Forbidden` |
| `POST` | `/api/leaves/review` | Approve or reject a leave request | Manager, Admin | `{"leaveId": 12, "status": "APPROVED\|REJECTED"}` | `200 OK`, `400 Bad Request`, `403 Forbidden`, `404 Not Found` |

---

### Sample API Requests & Responses

#### 1. Login (`POST /api/login`)
**Request:**
```bash
curl -i -X POST http://localhost:8080/employee-time-management/api/login \
  -H "Content-Type: application/json" \
  -c cookies.txt \
  -d '{"email": "employee@company.com", "password": "employee123"}'
```
**Response (`200 OK`):**
```json
{
  "success": true,
  "message": "Authentication successful.",
  "data": {
    "userId": 3,
    "name": "Alex Morgan",
    "email": "employee@company.com",
    "role": "EMPLOYEE",
    "department": "Engineering",
    "leaveBalance": 20,
    "roleBadge": "Standard Employee"
  }
}
```
*(Notice: Password and BCrypt hash fields are strictly omitted).*

#### 2. Clock In (`POST /api/attendance/clock-in`)
**Request:**
```bash
curl -i -X POST http://localhost:8080/employee-time-management/api/attendance/clock-in \
  -H "Content-Type: application/json" \
  -b cookies.txt \
  -d '{"notes": "Morning Shift"}'
```
**Response (`201 Created`):**
```json
{
  "success": true,
  "message": "Clock-in recorded successfully.",
  "data": {
    "recordId": 45,
    "userId": 3,
    "recordDate": "2026-11-23",
    "clockIn": "09:00:00",
    "clockOutDate": null,
    "clockOut": null,
    "hoursWorked": 0.0,
    "overtimeHours": 0.0,
    "status": "PRESENT",
    "notes": "Morning Shift"
  }
}
```

#### 3. Duplicate Clock-In Prevention (`POST /api/attendance/clock-in`)
**Response (`400 Bad Request`):**
```json
{
  "success": false,
  "error": "You have an active clock-in session from 2026-11-23 at 09:00:00. Please clock out before starting a new shift."
}
```

#### 4. Clock Out (`POST /api/attendance/clock-out`)
**Request:**
```bash
curl -i -X POST http://localhost:8080/employee-time-management/api/attendance/clock-out \
  -H "Content-Type: application/json" \
  -b cookies.txt \
  -d '{}'
```
**Response (`200 OK`):**
```json
{
  "success": true,
  "message": "Clock-out recorded successfully.",
  "data": {
    "recordId": 45,
    "userId": 3,
    "recordDate": "2026-11-23",
    "clockIn": "09:00:00",
    "clockOutDate": "2026-11-23",
    "clockOut": "17:30:00",
    "hoursWorked": 8.5,
    "overtimeHours": 0.5,
    "status": "PRESENT",
    "notes": "Morning Shift"
  }
}
```

#### 5. Apply for Leave (`POST /api/leaves/apply`)
**Request:**
```bash
curl -i -X POST http://localhost:8080/employee-time-management/api/leaves/apply \
  -H "Content-Type: application/json" \
  -b cookies.txt \
  -d '{"leaveType": "VACATION", "startDate": "2026-12-01", "endDate": "2026-12-03", "reason": "Family vacation"}'
```
**Response (`201 Created`):**
```json
{
  "success": true,
  "message": "Leave application submitted successfully.",
  "data": {
    "leaveId": 18,
    "userId": 3,
    "leaveType": "VACATION",
    "startDate": "2026-12-01",
    "endDate": "2026-12-03",
    "daysCount": 3,
    "reason": "Family vacation",
    "status": "PENDING"
  }
}
```

#### 6. Role Authorization Check: Employee Accessing Pending Leaves (`GET /api/leaves/pending`)
**Request:**
```bash
curl -i -X GET http://localhost:8080/employee-time-management/api/leaves/pending \
  -b cookies.txt
```
**Response (`403 Forbidden`):**
```json
{
  "success": false,
  "error": "Forbidden: Only Managers and Admins are authorized to view pending leave requests."
}
```

#### 7. Manager Reviews Leave (`POST /api/leaves/review`)
**Request (logged in as Manager):**
```bash
curl -i -X POST http://localhost:8080/employee-time-management/api/leaves/review \
  -H "Content-Type: application/json" \
  -b manager_cookies.txt \
  -d '{"leaveId": 18, "status": "APPROVED"}'
```
**Response (`200 OK`):**
```json
{
  "success": true,
  "message": "Leave request #18 has been successfully APPROVED."
}
```
*(Atomic database transaction deducts 3 days from Alex Morgan's leave balance in `users` table).*

---

---

## 🗄 Database Schema & Migration Strategy

### 1. `users` Table
* `user_id` (INT, Primary Key, Auto Increment)
* `name` (VARCHAR(100), NOT NULL)
* `email` (VARCHAR(100), UNIQUE, NOT NULL)
* `password` (VARCHAR(255), NOT NULL — BCrypt Hash `$2a$12$...`)
* `role` (VARCHAR(20), 'EMPLOYEE', 'MANAGER', 'ADMIN')
* `department` (VARCHAR(50), NOT NULL)
* `hourly_rate` (DECIMAL(7, 2), DEFAULT 25.00)
* `leave_balance` (INT, DEFAULT 20)
* `created_at` (TIMESTAMP, DEFAULT CURRENT_TIMESTAMP)

### 2. `attendance` Table (Review 2 Schema)
* `record_id` (INT, Primary Key, Auto Increment)
* `user_id` (INT, Foreign Key $\rightarrow$ `users.user_id`)
* `record_date` (DATE, NOT NULL — Clock-in date)
* `clock_in` (TIME, NOT NULL — Clock-in time)
* `clock_out_date` (DATE, NULL — Actual clock-out date, supports overnight shifts)
* `clock_out` (TIME, NULL — Actual clock-out time)
* `hours_worked` (DECIMAL(5, 2), DEFAULT 0.00)
* `overtime_hours` (DECIMAL(5, 2), DEFAULT 0.00)
* `status` (VARCHAR(20), 'PRESENT', 'HALF_DAY', 'LATE')
* `notes` (VARCHAR(255), NULL)
* `active_shift_marker` (INT, GENERATED ALWAYS AS `(IF(clock_out IS NULL, user_id, NULL))` VIRTUAL)
* **Constraints & Indexes**:
  * `INDEX idx_attendance_user_id (user_id)`
  * `UNIQUE KEY uq_active_user_shift (active_shift_marker)` $\rightarrow$ **Enforces at most 1 active shift per employee**
  * `INDEX idx_attendance_user_date (user_id, record_date)`

### 3. `leave_requests` Table
* `leave_id` (INT, Primary Key, Auto Increment)
* `user_id` (INT, Foreign Key $\rightarrow$ `users.user_id`)
* `leave_type` (VARCHAR(20), 'SICK', 'CASUAL', 'VACATION')
* `start_date` (DATE, NOT NULL)
* `end_date` (DATE, NOT NULL)
* `days_count` (INT, NOT NULL)
* `reason` (TEXT)
* `status` (VARCHAR(20), 'PENDING', 'APPROVED', 'REJECTED')
* `reviewed_by` (INT, Foreign Key $\rightarrow$ `users.user_id`)
* `applied_at` (TIMESTAMP, DEFAULT CURRENT_TIMESTAMP)

---

## 🔒 Password Security & BCrypt Migration

1. **Format Validation**: `PasswordUtils.isBCryptHash(str)` verifies standard 60-character BCrypt structure (`$2a$`, `$2b$`, `$2y$`).
2. **Re-Hashing Prevention**: `hashPassword` returns the string unchanged if already hashed, preventing catastrophic double-hashing.
3. **On-Login Conditional Migration**:
   * When an employee logs in, `UserDAO.authenticate()` checks `PasswordUtils.verifyPassword()`.
   * If the stored password is legacy plain text, it validates it and immediately executes a **conditional update**:
     ```sql
     UPDATE users SET password = ? WHERE user_id = ? AND password = ?
     ```
   * If multiple concurrent login requests occur, only one updates the row without conflict.
   * All demo accounts (`admin123`, `manager123`, `employee123`) work out of the box with zero forced password resets.

---

## 🧪 Automated Testing Suite (JUnit 5)

All integration tests execute against the dedicated **`employee_time_test_db`** to guarantee that live demo records in `employee_time_db` are never altered or deleted.

Run all tests via Maven:
```bash
mvn test
```

### Verified Test Results (47/47 Passed):
```
[INFO] Running com.timemanagement.ConcurrentClockInTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
  ✓ testConcurrentClockInPrevention (5 concurrent threads: 1 succeeds, 4 blocked by DB constraint)

[INFO] Running com.timemanagement.ConnectionPoolConcurrencyTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
  ✓ testConcurrentConnectionBorrowing (20 concurrent threads borrowing & returning connections)

[INFO] Running com.timemanagement.LiveDatabaseIntegrationTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
  ✓ testDatabaseInit (schema initialization & connection lease)
  ✓ testEmployeeAuth (valid & invalid credentials)
  ✓ testClockInAndDuplicatePrevention (prevents multiple open shifts)
  ✓ testClockOutAndDurationCalculation (hours worked & overtime)
  ✓ testLeaveRequestLifecycle (apply, pending list, approve & deduct)
  ✓ testReportServiceDataAggregation (stream calculations & CSV export)

[INFO] Running com.timemanagement.web.ServletIntegrationTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
  ✓ testLiveServletAuthentication (E2E login, SafeUserDTO without hash, session binding, logout)
  ✓ testLiveAttendanceFlow (E2E clock-in, duplicate prevention, today record, clock-out, history)
  ✓ testLiveLeaveWorkflow (E2E apply, 403 employee block, manager review, atomic DB deduction)

[INFO] Running com.timemanagement.web.ServletUnitTest
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0
  ✓ testLoginSuccess (200 OK, returns safe user DTO, binds HttpSession)
  ✓ testLoginInvalidCredentials (401 Unauthorized)
  ✓ testLoginEmptyPayload (400 Bad Request)
  ✓ testLogoutSuccess (session invalidated, 200 OK)
  ✓ testAuthFilterBlocksUnauthenticated (401 Unauthorized for /api/attendance/* and /api/leaves/*)
  ✓ testAuthFilterPassesAuthenticated (passes valid session through filter chain)
  ✓ testClockInSuccess (201 Created with AttendanceRecord)
  ✓ testDuplicateClockInPrevention (400 Bad Request on active shift conflict)
  ✓ testClockOutSuccess (200 OK with computed hours)
  ✓ testTodayRecord (200 OK with shift details)
  ✓ testAttendanceHistory (200 OK with history list)
  ✓ testLeaveApplySuccess (201 Created with LeaveRequest)
  ✓ testLeaveApplyInsufficientBalance (400 Bad Request)
  ✓ testLeaveList (200 OK with personal leaves)
  ✓ testLeavePendingAuthorization (403 Forbidden for employee, 200 OK for manager)
  ✓ testLeaveReviewAuthorizationAndExecution (403 Forbidden for employee, 200 OK for manager)

[INFO] Running com.timemanagement.TransactionRollbackTest
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
  ✓ testTransactionCommitDeductsBalance (atomic leave balance deduction)
  ✓ testTransactionRollbackOnInvalidLeave (failure rolls back without balance deduction)

[INFO] Running com.timemanagement.VerifySystemSuite
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0
  ✓ testModelInheritanceHierarchy (Employee, Manager, Admin extends User)
  ✓ testPolymorphicPermissions (canApproveLeaves & canManageUsers polymorphism)
  ✓ testDAOInterfaceCompliance (GenericDAO CRUD contracts)
  ✓ testHikariCPConfigurationValues (pool bounds and timeout)
  ✓ testPasswordUtilsBCryptCost (cost factor 12 & salt verification)
  ✓ testAttendanceStatusEnums (PRESENT, HALF_DAY, LATE, ON_LEAVE)
  ✓ testLeaveTypeAndStatusEnums (SICK, CASUAL, VACATION / PENDING, APPROVED, REJECTED)

[INFO] Running com.timemanagement.OvernightShiftTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
  ✓ testStandardDayShift (09:00 to 17:30 = 8.5h worked, 0.5h overtime)
  ✓ testOvernightShiftCrossingMidnight (22:00 to 06:00 next day = 8.0h)
  ✓ testOvernightShiftWithOvertime (20:00 to 06:30 next day = 10.5h worked, 2.5h overtime)
  ✓ testHalfDayShift (4.0h = HALF_DAY)
  ✓ testInvalidClockOutThrowsException (Clock-out before clock-in throws IllegalArgumentException)

[INFO] Running com.timemanagement.PasswordSecurityTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
  ✓ testBCryptFormat (validates 60-character hash structure)
  ✓ testSaltUniqueness (verifies unique salt per invocation)
  ✓ testPasswordVerification (validates correct/incorrect credentials)
  ✓ testAvoidDoubleHashing (idempotent hash generation)
  ✓ testLegacyPlainTextFallback (legacy authentication support)
  ✓ testOnLoginMigration (conditionally upgrades plain-text to BCrypt in DB)

[INFO] Results: Tests run: 47, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

---

## 🚀 How to Run

### Prerequisites
* **JDK 17 or higher** (Tested on OpenJDK 27 on Apple Silicon M1 macOS)
* **MySQL Server** running locally on port `3306`
* **Maven 3.8+**
* **Apache Tomcat 10.1+** (for Servlet Backend WAR deployment)

### Step 1: Ensure MySQL is Running
```bash
# macOS (Homebrew)
brew services start mysql
```

### Step 2: Configure Environment (Optional)
By default, the application connects to `localhost:3306/employee_time_db` with `root` and empty password.
You can override credentials using environment variables:
```bash
export DB_URL="jdbc:mysql://localhost:3306/employee_time_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&createDatabaseIfNotExist=true"
export DB_USER="root"
export DB_PASSWORD=""
```
Or copy the template:
```bash
cp src/main/resources/db.properties.example src/main/resources/db.properties
```

---

### Step 3A: Launch the Primary Swing Desktop Application
The desktop application is completely preserved and launches via `run.sh`:
```bash
# Using standard run script
./run.sh

# Or directly via Maven
mvn clean compile exec:java
```

---

### Step 3B: Package & Deploy the Servlet Backend (Apache Tomcat 10.1)

#### 1. Build the WAR file:
```bash
mvn clean package
```
This produces `target/employee-time-management.war`.

#### 2. Deploy to Apache Tomcat 10.1:
1. Copy the WAR file to Tomcat's `webapps/` folder:
   ```bash
   cp target/employee-time-management.war $CATALINA_HOME/webapps/
   ```
2. Start Tomcat:
   ```bash
   $CATALINA_HOME/bin/startup.sh
   ```
   *(On Windows: `%CATALINA_HOME%\bin\startup.bat`)*
3. Tomcat automatically expands the WAR and mounts the application at:
   ```
   http://localhost:8080/employee-time-management/
   ```
4. Access endpoints:
   ```bash
   # Test Login API
   curl -i -X POST http://localhost:8080/employee-time-management/api/login \
     -H "Content-Type: application/json" \
     -c cookies.txt \
     -d '{"email":"employee@company.com","password":"employee123"}'
   ```
5. View Tomcat logs:
   ```bash
   tail -f $CATALINA_HOME/logs/catalina.out
   ```
```

---

## 🔑 Demo Credentials

The modern login screen includes **1-Click Autofill Buttons** for instant evaluation:

| Role | Email | Password | Permissions |
| :--- | :--- | :--- | :--- |
| **Admin** | `admin@company.com` | `admin123` | Full system access, team logs, manage users, approve/reject leaves |
| **Manager** | `manager@company.com` | `manager123` | Punch in/out, view team attendance, approve/reject leave requests |
| **Employee** | `employee@company.com` | `employee123` | Punch in/out, view personal history, apply for leave, monthly report export |

---

## 📊 Review 2 Presentation Guide

When presenting for Review 2, highlight the following technical improvements:

1. **Slide 1: Problem Statement & Review 1 Feedback**:
   * Review 1 used a shared Singleton connection resulting in multi-threading concurrency risks.
   * Passwords were stored in plain text.
   * Overnight shifts crossing midnight produced negative durations clamped to zero.
2. **Slide 2: Connection Pooling Architecture (HikariCP)**:
   * Explain HikariCP connection pool configuration (`maxPoolSize=10`, `minIdle=2`, `timeout=30s`).
   * Show how all DAOs borrow isolated connections via `try-with-resources`.
3. **Slide 3: Transaction Isolation & ACID Integrity**:
   * Explain `TRANSACTION_READ_COMMITTED` isolation in `LeaveDAO.updateStatus`.
   * Demonstrate atomic commit on approval and rollback on failure.
4. **Slide 4: Password Security & Seamless Migration**:
   * Explain BCrypt adaptive salt and cost factor 12.
   * Demonstrate conditional on-login migration (`UPDATE users SET password = ? WHERE user_id = ? AND password = ?`).
5. **Slide 5: Overnight Shift Handling**:
   * Show transition to `LocalDateTime` and `clock_out_date`.
   * Demonstrate 22:00 to 06:00 calculation (8.0 hours worked).
   * Show how invalid clock-out timestamps are strictly rejected.
6. **Slide 6: Database-Level Duplicate Shift Prevention**:
   * Present the virtual generated column `active_shift_marker` with `UNIQUE KEY uq_active_user_shift`.
   * Show how concurrent clock-ins are blocked by MySQL itself.
7. **Slide 7: Automated Testing & Verification**:
   * Present JUnit 5 test report (15/15 tests passing).
   * Explain test isolation in `employee_time_test_db`.
