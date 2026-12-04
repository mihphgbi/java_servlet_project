package com.onlinestore.model;

public record AccountSummary(long id, String fullName, String email, UserRole role, UserStatus status, String creatorName) {
    public long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public UserRole getRole() {
        return role;
    }

    public UserStatus getStatus() {
        return status;
    }

    public String getCreatorName() {
        return creatorName;
    }
}
