package com.onlinestore.model;

import java.io.Serial;
import java.io.Serializable;

public class AuthenticatedUser implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final long id;
    private final String email;
    private final String fullName;
    private final UserRole role;

    public AuthenticatedUser(long id, String email, String fullName, UserRole role) {
        this.id = id;
        this.email = email;
        this.fullName = fullName;
        this.role = role;
    }

    public static AuthenticatedUser from(User user) {
        return new AuthenticatedUser(user.getId(), user.getEmail(), user.getFullName(), user.getRole());
    }

    public long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public UserRole getRole() {
        return role;
    }
}

