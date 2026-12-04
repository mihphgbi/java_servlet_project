package com.onlinestore.filter;

import com.onlinestore.model.UserRole;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoleAccessPolicyTest {
    @Test
    void adminAreaAllowsAdminAndAgentButRejectsCustomer() {
        assertTrue(RoleAccessPolicy.isAllowed("/admin/dashboard", UserRole.ADMIN));
        assertTrue(RoleAccessPolicy.isAllowed("/admin/dashboard", UserRole.AGENT));
        assertTrue(RoleAccessPolicy.isAllowed("/admin/accounts", UserRole.ADMIN));
        assertTrue(RoleAccessPolicy.isAllowed("/admin/accounts", UserRole.AGENT));
        assertFalse(RoleAccessPolicy.isAllowed("/admin/accounts", UserRole.CUSTOMER));
        assertTrue(RoleAccessPolicy.isAllowed("/admin/accounts/create", UserRole.ADMIN));
        assertTrue(RoleAccessPolicy.isAllowed("/admin/accounts/create", UserRole.AGENT));
        assertTrue(RoleAccessPolicy.isAllowed("/admin/products", UserRole.ADMIN));
        assertTrue(RoleAccessPolicy.isAllowed("/admin/products", UserRole.AGENT));
        assertTrue(RoleAccessPolicy.isAllowed("/admin/categories", UserRole.ADMIN));
        assertTrue(RoleAccessPolicy.isAllowed("/admin/categories", UserRole.AGENT));
        assertFalse(RoleAccessPolicy.isAllowed("/admin/categories", UserRole.CUSTOMER));
        assertTrue(RoleAccessPolicy.isAllowed("/admin/appearance", UserRole.ADMIN));
        assertTrue(RoleAccessPolicy.isAllowed("/admin/appearance", UserRole.AGENT));
        assertFalse(RoleAccessPolicy.isAllowed("/admin/appearance", UserRole.CUSTOMER));
        assertTrue(RoleAccessPolicy.isAllowed("/admin/products/edit", UserRole.ADMIN));
        assertFalse(RoleAccessPolicy.isAllowed("/admin/dashboard", UserRole.CUSTOMER));
    }

    @Test
    void rejectsUnknownManagementPath() {
        assertFalse(RoleAccessPolicy.isAllowed("/admin/unknown", UserRole.ADMIN));
        assertFalse(RoleAccessPolicy.isAllowed("/admin/unknown", UserRole.AGENT));
        assertFalse(RoleAccessPolicy.isAllowed("/staff/dashboard", UserRole.AGENT));
    }

    @Test
    void categoryMutationRoutesRequireAdmin() {
        for (String path : java.util.List.of("/admin/categories/create", "/admin/categories/edit", "/admin/categories/delete")) {
            assertTrue(RoleAccessPolicy.isAllowed(path, UserRole.ADMIN));
            assertFalse(RoleAccessPolicy.isAllowed(path, UserRole.AGENT));
            assertFalse(RoleAccessPolicy.isAllowed(path, UserRole.CUSTOMER));
        }
    }

    @Test
    void accountProfileAndCrudRequireManagementRole() {
        for (String path : java.util.List.of("/admin/account", "/admin/accounts/edit", "/admin/accounts/delete")) {
            assertTrue(RoleAccessPolicy.isAllowed(path, UserRole.ADMIN));
            assertTrue(RoleAccessPolicy.isAllowed(path, UserRole.AGENT));
            assertFalse(RoleAccessPolicy.isAllowed(path, UserRole.CUSTOMER));
        }
    }

    @Test
    void productDeletionOnlyAllowsManagementRoles() {
        assertTrue(RoleAccessPolicy.isAllowed("/admin/products/delete", UserRole.ADMIN));
        assertTrue(RoleAccessPolicy.isAllowed("/admin/products/delete", UserRole.AGENT));
        assertFalse(RoleAccessPolicy.isAllowed("/admin/products/delete", UserRole.CUSTOMER));
        assertFalse(RoleAccessPolicy.isAllowed("/admin/products/delete", null));
    }
}
