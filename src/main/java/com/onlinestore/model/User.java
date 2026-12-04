package com.onlinestore.model;

public class User {
    private final long id;
    private final String email;
    private final String passwordHash;
    private final String fullName;
    private final String phone;
    private final String address;
    private final UserRole role;
    private final UserStatus status;
    private final boolean verified;
    private final Long createdBy;

    public User(
            long id,
            String email,
            String passwordHash,
            String fullName,
            String phone,
            String address,
            UserRole role,
            UserStatus status,
            boolean verified
    ) {
        this(id, email, passwordHash, fullName, phone, address, role, status, verified, null);
    }

    public User(long id, String email, String passwordHash, String fullName, String phone,
                String address, UserRole role, UserStatus status, boolean verified, Long createdBy) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.phone = phone;
        this.address = address;
        this.role = role;
        this.status = status;
        this.verified = verified;
        this.createdBy = createdBy;
    }

    public long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPhone() {
        return phone;
    }

    public String getAddress() {
        return address;
    }

    public UserRole getRole() {
        return role;
    }

    public UserStatus getStatus() {
        return status;
    }

    public boolean isVerified() {
        return verified;
    }

    public Long getCreatedBy() {
        return createdBy;
    }
}

