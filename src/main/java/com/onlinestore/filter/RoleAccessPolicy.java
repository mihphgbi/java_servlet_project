package com.onlinestore.filter;

import com.onlinestore.model.UserRole;

import java.util.Map;
import java.util.Set;

public final class RoleAccessPolicy {
    private static final Set<UserRole> ADMIN_AREA_ROLES = Set.of(UserRole.ADMIN, UserRole.AGENT);
    private static final Set<UserRole> ADMIN_ONLY = Set.of(UserRole.ADMIN);
    private static final Map<String, Set<UserRole>> ACCESS_RULES = Map.ofEntries(
            Map.entry("/admin/dashboard", ADMIN_AREA_ROLES),
            Map.entry("/admin/categories", ADMIN_AREA_ROLES),
            Map.entry("/admin/categories/create", ADMIN_ONLY),
            Map.entry("/admin/categories/edit", ADMIN_ONLY),
            Map.entry("/admin/categories/delete", ADMIN_ONLY),
            Map.entry("/admin/appearance", ADMIN_AREA_ROLES),
            Map.entry("/admin/accounts", ADMIN_AREA_ROLES),
            Map.entry("/admin/accounts/create", ADMIN_AREA_ROLES),
            Map.entry("/admin/accounts/edit", ADMIN_AREA_ROLES),
            Map.entry("/admin/accounts/delete", ADMIN_AREA_ROLES),
            Map.entry("/admin/account", ADMIN_AREA_ROLES),
            Map.entry("/admin/products", ADMIN_AREA_ROLES),
            Map.entry("/admin/products/new", ADMIN_AREA_ROLES),
            Map.entry("/admin/products/edit", ADMIN_AREA_ROLES),
            Map.entry("/admin/products/archive", ADMIN_AREA_ROLES),
            Map.entry("/admin/products/delete", ADMIN_AREA_ROLES)
    );

    private RoleAccessPolicy() {
    }

    public static boolean isAllowed(String servletPath, UserRole role) {
        return role != null && ACCESS_RULES.getOrDefault(servletPath, Set.of()).contains(role);
    }
}
