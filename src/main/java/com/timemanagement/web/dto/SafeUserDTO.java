package com.timemanagement.web.dto;

import com.timemanagement.model.User;
import com.timemanagement.model.enums.Role;

/**
 * Safe Data Transfer Object for User representations in API responses.
 * Strict Security Invariant: Never contains password or password hash fields.
 */
public class SafeUserDTO {

    private int userId;
    private String name;
    private String email;
    private Role role;
    private String department;
    private int leaveBalance;
    private String roleBadge;

    public SafeUserDTO() {
    }

    public SafeUserDTO(int userId, String name, String email, Role role, String department, int leaveBalance, String roleBadge) {
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.role = role;
        this.department = department;
        this.leaveBalance = leaveBalance;
        this.roleBadge = roleBadge;
    }

    public static SafeUserDTO fromUser(User user) {
        if (user == null) {
            return null;
        }
        return new SafeUserDTO(
                user.getUserId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getDepartment(),
                user.getLeaveBalance(),
                user.getRoleBadge()
        );
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public int getLeaveBalance() {
        return leaveBalance;
    }

    public void setLeaveBalance(int leaveBalance) {
        this.leaveBalance = leaveBalance;
    }

    public String getRoleBadge() {
        return roleBadge;
    }

    public void setRoleBadge(String roleBadge) {
        this.roleBadge = roleBadge;
    }
}
