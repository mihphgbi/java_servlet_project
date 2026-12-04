package com.onlinestore.controller.account;

import com.onlinestore.exception.DataAccessException;
import com.onlinestore.listener.ApplicationContextKeys;
import com.onlinestore.model.AuthenticatedUser;
import com.onlinestore.model.User;
import com.onlinestore.model.UserRole;
import com.onlinestore.model.UserStatus;
import com.onlinestore.service.account.AccountService;
import com.onlinestore.service.account.AccountService.AccountCreationResult;
import com.onlinestore.service.account.AccountService.AccountCreationStatus;
import com.onlinestore.service.account.AccountService.AccountListResult;
import com.onlinestore.service.account.AccountService.AccountListStatus;
import com.onlinestore.service.account.AccountService.ProfileUpdateResult;
import com.onlinestore.service.account.AccountService.AccountMutationResult;
import com.onlinestore.service.account.AccountService.AccountMutationStatus;
import com.onlinestore.util.FlashMessages;
import com.onlinestore.util.SessionKeys;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

@WebServlet(
        name = "AccountServlet",
        urlPatterns = {"/account", "/admin/account", "/admin/accounts", "/admin/accounts/create",
                "/admin/accounts/edit", "/admin/accounts/delete"}
)
public class AccountServlet extends HttpServlet {
    private static final Logger LOGGER = LoggerFactory.getLogger(AccountServlet.class);
    private static final String ADMIN_ACCOUNTS_PATH = "/admin/accounts";
    private static final String CREATE_ACCOUNT_PATH = "/admin/accounts/create";

    private AccountService accountService;

    @Override
    public void init() throws ServletException {
        Object service = getServletContext().getAttribute(ApplicationContextKeys.ACCOUNT_SERVICE);
        if (!(service instanceof AccountService accounts)) {
            throw new ServletException("AccountService chưa được khởi tạo.");
        }
        accountService = accounts;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        switch (request.getServletPath()) {
            case "/account" -> {
                if (getAuthenticatedUser(request).getRole() != UserRole.CUSTOMER) {
                    response.sendRedirect(request.getContextPath() + "/admin/account");
                } else {
                    showAccount(request, response);
                }
            }
            case "/admin/account" -> showAccount(request, response);
            case ADMIN_ACCOUNTS_PATH -> listAccounts(request, response);
            case CREATE_ACCOUNT_PATH -> showCreationForm(request, response, getAuthenticatedUser(request));
            case "/admin/accounts/edit" -> showEditForm(request, response, false);
            default -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if ("/account".equals(request.getServletPath()) || "/admin/account".equals(request.getServletPath())) {
            updateProfile(request, response);
            return;
        }
        if ("/admin/accounts/edit".equals(request.getServletPath())) {
            updateAccount(request, response);
            return;
        }
        if ("/admin/accounts/delete".equals(request.getServletPath())) {
            deleteAccount(request, response);
            return;
        }
        if (!CREATE_ACCOUNT_PATH.equals(request.getServletPath())) {
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }

        AuthenticatedUser creator = getAuthenticatedUser(request);
        String role = request.getParameter("role");
        String fullName = request.getParameter("fullName");
        String email = request.getParameter("email");
        String phone = request.getParameter("phone");
        String address = request.getParameter("address");
        preserveFormValues(request, role, fullName, email, phone, address);

        try {
            AccountCreationResult result = accountService.create(
                    creator,
                    role,
                    fullName,
                    email,
                    phone,
                    address,
                    request.getParameter("password"),
                    request.getParameter("passwordConfirmation")
            );
            if (result.isSuccess()) {
                FlashMessages.success(
                        request.getSession(true),
                        "Tài khoản đã được tạo và có thể đăng nhập ngay."
                );
                response.sendRedirect(request.getContextPath() + ADMIN_ACCOUNTS_PATH);
                return;
            }

            request.setAttribute("validationErrors", result.validationErrors());
            response.setStatus(statusCode(result.status()));
            showCreationForm(request, response, creator);
        } catch (DataAccessException exception) {
            LOGGER.error("Không thể tạo tài khoản do lỗi dữ liệu. [{} {}]", request.getMethod(), request.getServletPath(), exception);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute(
                    "accountCreationError",
                    "Hệ thống đang tạm gián đoạn. Vui lòng thử lại sau."
            );
            showCreationForm(request, response, creator);
        }
    }

    private void listAccounts(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        UserRole actorRole = getAuthenticatedUser(request).getRole();
        String keyword = trim(request.getParameter("q"));
        String selectedRole = trim(request.getParameter("role")).toUpperCase(Locale.ROOT);
        request.setAttribute("pageTitle", "Quản lý tài khoản");
        request.setAttribute("activePage", "accountManagement");
        request.setAttribute("keyword", keyword);
        request.setAttribute("selectedRole", selectedRole);
        request.setAttribute("roleOptions", accountService.getViewableRoles(actorRole));
        request.setAttribute("showAccountCreator", actorRole == UserRole.ADMIN);
        request.setAttribute("authenticatedUserId", getAuthenticatedUser(request).getId());
        response.setHeader("Cache-Control", "no-store");

        try {
            AccountListResult result = accountService.listAccounts(
                    getAuthenticatedUser(request), keyword, selectedRole,
                    parseInt(request.getParameter("page"), "page"), parseInt(request.getParameter("size"), "size")
            );
            if (result.status() == AccountListStatus.FORBIDDEN) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            if (result.status() == AccountListStatus.INVALID_INPUT) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                request.setAttribute("validationErrors", result.validationErrors());
            } else {
                request.setAttribute("accounts", result.accounts());
                request.setAttribute("pageNumber", result.page());
                request.setAttribute("pageSize", result.size());
                request.setAttribute("hasNextPage", result.hasNext());
            }
        } catch (DataAccessException exception) {
            LOGGER.error("Không thể tải danh sách tài khoản. [{} {}]", request.getMethod(), request.getServletPath(), exception);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute("accountListError", "Không thể tải danh sách tài khoản. Vui lòng thử lại sau.");
        }

        request.getRequestDispatcher("/WEB-INF/views/management/accounts.jsp").forward(request, response);
    }

    private int parseInt(String value, String parameterName) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Integer.parseInt(trim(value));
        } catch (NumberFormatException exception) {
            LOGGER.warn("Tham số {} không đúng định dạng số nguyên khi liệt kê tài khoản.", parameterName);
            return 0;
        }
    }

    private void showAccount(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        AuthenticatedUser authenticatedUser = getAuthenticatedUser(request);
        try {
            User account = accountService.getProfile(authenticatedUser.getId()).orElse(null);
            if (account == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            forwardAccount(request, response, account);
        } catch (DataAccessException exception) {
            handleProfileDataFailure(request, response, exception);
        }
    }

    private void updateProfile(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        AuthenticatedUser authenticatedUser = getAuthenticatedUser(request);
        String fullName = request.getParameter("fullName");
        String phone = request.getParameter("phone");
        String address = request.getParameter("address");
        preserveProfileFormValues(request, fullName, phone, address);

        try {
            ProfileUpdateResult result = accountService.updateProfile(
                    authenticatedUser.getId(),
                    fullName,
                    phone,
                    address
            );
            if (result.isSuccess()) {
                HttpSession session = request.getSession(false);
                session.setAttribute(
                        SessionKeys.AUTHENTICATED_USER,
                        AuthenticatedUser.from(result.user())
                );
                FlashMessages.success(session, "Thông tin tài khoản đã được cập nhật.");
                response.sendRedirect(request.getContextPath() + profilePath(request));
                return;
            }
            if (result.status() == AccountService.ProfileUpdateStatus.NOT_FOUND) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }

            User account = accountService.getProfile(authenticatedUser.getId()).orElse(null);
            if (account == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            request.setAttribute("validationErrors", result.validationErrors());
            request.setAttribute("profileEditOpen", true);
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            forwardAccount(request, response, account);
        } catch (DataAccessException exception) {
            handleProfileDataFailure(request, response, exception);
        }
    }

    private void forwardAccount(
            HttpServletRequest request,
            HttpServletResponse response,
            User account
    ) throws ServletException, IOException {
        request.setAttribute("account", account);
        if (request.getAttribute("profileFullName") == null) {
            preserveProfileFormValues(
                    request,
                    account.getFullName(),
                    account.getPhone(),
                    account.getAddress()
            );
        }
        boolean adminProfile = "/admin/account".equals(profilePath(request));
        request.setAttribute("pageTitle", adminProfile ? "Thông tin tài khoản" : "Tài khoản của tôi");
        request.setAttribute("activePage", "account");
        request.setAttribute("bodyClass", "account-page");
        request.setAttribute("profilePath", profilePath(request));
        response.setHeader("Cache-Control", "no-store");
        request.getRequestDispatcher(adminProfile
                ? "/WEB-INF/views/management/profile.jsp"
                : "/WEB-INF/views/account/index.jsp").forward(request, response);
    }

    private String profilePath(HttpServletRequest request) {
        return getAuthenticatedUser(request).getRole() == UserRole.CUSTOMER ? "/account" : "/admin/account";
    }

    private void showEditForm(HttpServletRequest request, HttpServletResponse response, boolean preserve)
            throws ServletException, IOException {
        Long userId = parseId(request.getParameter("id"));
        if (userId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        try {
            AuthenticatedUser actor = getAuthenticatedUser(request);
            User account = accountService.findManagedAccount(actor, userId).orElse(null);
            if (account == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            if (!preserve) {
                preserveFormValues(request, account.getRole().name(), account.getFullName(),
                        account.getEmail(), account.getPhone(), account.getAddress());
                request.setAttribute("selectedStatus", account.getStatus().name());
            }
            request.setAttribute("pageTitle", "Sửa tài khoản");
            request.setAttribute("activePage", "accountManagement");
            request.setAttribute("editing", true);
            request.setAttribute("accountId", userId);
            request.setAttribute("accountCreationPath", "/admin/accounts/edit");
            request.setAttribute("creatableRoles", accountService.getEditableRoles(actor, account));
            request.setAttribute("statusOptions", List.of(UserStatus.ACTIVE, UserStatus.INACTIVE, UserStatus.LOCKED));
            response.setHeader("Cache-Control", "no-store");
            request.getRequestDispatcher("/WEB-INF/views/management/create-account.jsp").forward(request, response);
        } catch (DataAccessException exception) {
            handleProfileDataFailure(request, response, exception);
        }
    }

    private void updateAccount(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Long userId = parseId(request.getParameter("id"));
        if (userId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        preserveFormValues(request, request.getParameter("role"), request.getParameter("fullName"),
                request.getParameter("email"), request.getParameter("phone"), request.getParameter("address"));
        request.setAttribute("selectedStatus", trim(request.getParameter("status")));
        try {
            AuthenticatedUser actor = getAuthenticatedUser(request);
            AccountMutationResult result = accountService.update(actor, userId,
                    request.getParameter("fullName"), request.getParameter("email"), request.getParameter("phone"),
                    request.getParameter("address"), request.getParameter("role"), request.getParameter("status"));
            if (result.isSuccess()) {
                if (actor.getId() == userId) {
                    request.getSession(false).setAttribute(SessionKeys.AUTHENTICATED_USER, AuthenticatedUser.from(result.user()));
                }
                FlashMessages.success(request.getSession(), "Đã cập nhật tài khoản.");
                response.sendRedirect(request.getContextPath() + ADMIN_ACCOUNTS_PATH);
                return;
            }
            if (sendMutationError(response, result)) return;
            response.setStatus(result.status() == AccountMutationStatus.EMAIL_ALREADY_EXISTS
                    ? HttpServletResponse.SC_CONFLICT : HttpServletResponse.SC_BAD_REQUEST);
            request.setAttribute("validationErrors", result.validationErrors());
        } catch (DataAccessException exception) {
            LOGGER.error("Không thể cập nhật tài khoản. [{} {}]", request.getMethod(), request.getServletPath(), exception);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute("accountCreationError", "Không thể cập nhật tài khoản. Vui lòng thử lại sau.");
        }
        showEditForm(request, response, true);
    }

    private void deleteAccount(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Long userId = parseId(request.getParameter("id"));
        if (userId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        try {
            AccountMutationResult result = accountService.delete(getAuthenticatedUser(request), userId);
            if (sendMutationError(response, result)) return;
            if (result.isSuccess()) {
                FlashMessages.success(request.getSession(), "Đã xóa tài khoản khỏi danh sách.");
            } else {
                FlashMessages.error(request.getSession(), result.validationErrors().get("account"));
            }
            response.sendRedirect(request.getContextPath() + ADMIN_ACCOUNTS_PATH);
        } catch (DataAccessException exception) {
            LOGGER.error("Không thể xóa tài khoản. [{} {}]", request.getMethod(), request.getServletPath(), exception);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
    }

    private boolean sendMutationError(HttpServletResponse response, AccountMutationResult result) throws IOException {
        if (result.status() == AccountMutationStatus.FORBIDDEN || result.status() == AccountMutationStatus.NOT_FOUND) {
            response.sendError(result.status() == AccountMutationStatus.FORBIDDEN
                    ? HttpServletResponse.SC_FORBIDDEN : HttpServletResponse.SC_NOT_FOUND);
            return true;
        }
        return false;
    }

    private Long parseId(String rawId) {
        try {
            long id = Long.parseLong(trim(rawId));
            return id > 0 ? id : null;
        } catch (NumberFormatException exception) {
            LOGGER.warn("Tham số id không đúng định dạng mã tài khoản.");
            return null;
        }
    }

    private void preserveProfileFormValues(
            HttpServletRequest request,
            String fullName,
            String phone,
            String address
    ) {
        request.setAttribute("profileFullName", trim(fullName));
        request.setAttribute("profilePhone", trim(phone));
        request.setAttribute("profileAddress", trim(address));
    }

    private void handleProfileDataFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            DataAccessException exception
    ) throws IOException {
        LOGGER.error("Không thể xử lý hồ sơ tài khoản do lỗi dữ liệu. [{} {}]", request.getMethod(), request.getServletPath(), exception);
        response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
    }

    private int statusCode(AccountCreationStatus status) {
        return switch (status) {
            case EMAIL_ALREADY_EXISTS -> HttpServletResponse.SC_CONFLICT;
            case FORBIDDEN_ROLE -> HttpServletResponse.SC_FORBIDDEN;
            default -> HttpServletResponse.SC_BAD_REQUEST;
        };
    }

    private void showCreationForm(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticatedUser creator
    ) throws ServletException, IOException {
        request.setAttribute("pageTitle", "Tạo tài khoản");
        request.setAttribute("activePage", "accountManagement");
        request.setAttribute(
                "creatableRoles",
                accountService.getCreatableRoles(creator.getRole())
        );
        request.setAttribute("accountCreationPath", request.getServletPath());
        request.getRequestDispatcher("/WEB-INF/views/management/create-account.jsp")
                .forward(request, response);
    }

    private void preserveFormValues(
            HttpServletRequest request,
            String role,
            String fullName,
            String email,
            String phone,
            String address
    ) {
        request.setAttribute("selectedRole", trim(role));
        request.setAttribute("fullName", trim(fullName));
        request.setAttribute("email", trim(email));
        request.setAttribute("phone", trim(phone));
        request.setAttribute("address", trim(address));
    }

    private AuthenticatedUser getAuthenticatedUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return (AuthenticatedUser) session.getAttribute(SessionKeys.AUTHENTICATED_USER);
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
