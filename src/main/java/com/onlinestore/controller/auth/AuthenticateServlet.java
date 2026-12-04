package com.onlinestore.controller.auth;

import com.onlinestore.exception.DataAccessException;
import com.onlinestore.exception.EmailDeliveryException;
import com.onlinestore.listener.ApplicationContextKeys;
import com.onlinestore.model.AuthenticatedUser;
import com.onlinestore.model.UserRole;
import com.onlinestore.service.account.AccountService;
import com.onlinestore.service.account.AccountService.AccountCreationResult;
import com.onlinestore.service.account.AccountService.AccountCreationStatus;
import com.onlinestore.service.auth.AuthenticationService;
import com.onlinestore.service.auth.AuthenticationService.AuthenticationResult;
import com.onlinestore.service.auth.AuthenticationService.AuthenticationStatus;
import com.onlinestore.util.CsrfTokenManager;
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

@WebServlet(
        name = "AuthenticateServlet",
        urlPatterns = {"/login", "/register", "/logout"}
)
public class AuthenticateServlet extends HttpServlet {
    private static final Logger LOGGER = LoggerFactory.getLogger(AuthenticateServlet.class);
    private static final String LOGIN_PATH = "/login";
    private static final String REGISTER_PATH = "/register";
    private static final String LOGOUT_PATH = "/logout";

    private AuthenticationService authenticationService;
    private AccountService accountService;

    @Override
    public void init() throws ServletException {
        Object authenticationServiceAttribute = getServletContext().getAttribute(
                ApplicationContextKeys.AUTHENTICATION_SERVICE
        );
        if (!(authenticationServiceAttribute instanceof AuthenticationService)) {
            throw new ServletException("AuthenticationService chưa được khởi tạo.");
        }
        authenticationService = (AuthenticationService) authenticationServiceAttribute;

        Object accountServiceAttribute = getServletContext().getAttribute(ApplicationContextKeys.ACCOUNT_SERVICE);
        if (!(accountServiceAttribute instanceof AccountService accounts)) {
            throw new ServletException("AccountService chưa được khởi tạo.");
        }
        accountService = accounts;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        switch (request.getServletPath()) {
            case LOGIN_PATH -> showLogin(request, response);
            case REGISTER_PATH -> showRegistration(request, response);
            default -> response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        switch (request.getServletPath()) {
            case LOGIN_PATH -> login(request, response);
            case REGISTER_PATH -> register(request, response);
            case LOGOUT_PATH -> logout(request, response);
            default -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private void showLogin(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        AuthenticatedUser authenticatedUser = getAuthenticatedUser(request);
        if (authenticatedUser != null) {
            redirectAfterLogin(request, response, authenticatedUser.getRole());
            return;
        }
        forwardLoginForm(request, response);
    }

    private void login(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String email = request.getParameter("email");
        String password = request.getParameter("password");
        request.setAttribute("email", trim(email));

        try {
            AuthenticationResult result = authenticationService.authenticate(email, password);
            if (result.isSuccess()) {
                HttpSession session = request.getSession(true);
                request.changeSessionId();
                session.setAttribute(SessionKeys.AUTHENTICATED_USER, result.user());
                CsrfTokenManager.rotate(session);
                FlashMessages.success(session, "Chào mừng bạn quay lại, " + result.user().getFullName() + "!");
                redirectAfterLogin(request, response, result.user().getRole());
                return;
            }

            applyLoginFailure(request, response, result);
            forwardLoginForm(request, response);
        } catch (DataAccessException exception) {

            LOGGER.error("Không thể xử lý đăng nhập do lỗi dữ liệu. [{} {}]", request.getMethod(), request.getServletPath(), exception);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute(
                    "loginError",
                    "Hệ thống đăng nhập đang tạm gián đoạn. Vui lòng thử lại sau."
            );
            forwardLoginForm(request, response);
        }
    }

    private void applyLoginFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationResult result
    ) {
        request.setAttribute("validationErrors", result.validationErrors());
        AuthenticationStatus status = result.status();

        switch (status) {
            case INVALID_INPUT -> response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            case INVALID_CREDENTIALS -> {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                request.setAttribute("loginError", "Email hoặc mật khẩu không chính xác.");
            }
            case ACCOUNT_LOCKED -> {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                request.setAttribute(
                        "loginError",
                        "Tài khoản đã bị khóa. Vui lòng liên hệ quản trị viên."
                );
            }
            case ACCOUNT_INACTIVE -> {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                request.setAttribute("loginError", "Tài khoản hiện không hoạt động.");
            }
            default -> throw new IllegalStateException(
                    "Trạng thái đăng nhập không hợp lệ: " + status
            );
        }
    }

    private void showRegistration(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        AuthenticatedUser authenticatedUser = getAuthenticatedUser(request);
        if (authenticatedUser != null) {
            redirectAfterLogin(request, response, authenticatedUser.getRole());
            return;
        }
        forwardRegistrationForm(request, response);
    }

    private void register(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        AuthenticatedUser authenticatedUser = getAuthenticatedUser(request);
        if (authenticatedUser != null) {
            redirectAfterLogin(request, response, authenticatedUser.getRole());
            return;
        }

        String fullName = request.getParameter("fullName");
        String email = request.getParameter("email");
        String phone = request.getParameter("phone");
        String address = request.getParameter("address");
        preserveRegistrationFormValues(request, fullName, email, phone, address);

        try {
            AccountCreationResult result = accountService.register(
                    fullName,
                    email,
                    phone,
                    address,
                    request.getParameter("password"),
                    request.getParameter("passwordConfirmation")
            );

            if (result.isSuccess()) {
                HttpSession session = request.getSession(true);
                FlashMessages.success(
                        session,
                        "Đăng ký thành công. Bạn có thể đăng nhập ngay."
                );
                redirectLogin(request, response);
                return;
            }

            request.setAttribute("validationErrors", result.validationErrors());
            response.setStatus(result.status() == AccountCreationStatus.EMAIL_ALREADY_EXISTS
                    ? HttpServletResponse.SC_CONFLICT
                    : HttpServletResponse.SC_BAD_REQUEST);
            forwardRegistrationForm(request, response);
        } catch (EmailDeliveryException exception) {
            LOGGER.error("Không thể gửi email xác minh sau đăng ký. [{} {}]", request.getMethod(), request.getServletPath(), exception);
            HttpSession session = request.getSession(true);
            FlashMessages.success(
                    session,
                    "Tài khoản đã được tạo. Bạn có thể đăng nhập ngay mà không cần xác minh email."
            );
            redirectLogin(request, response);
        } catch (DataAccessException exception) {
            LOGGER.error("Không thể xử lý đăng ký do lỗi dữ liệu. [{} {}]", request.getMethod(), request.getServletPath(), exception);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute(
                    "registrationError",
                    "Hệ thống đăng ký đang tạm gián đoạn. Vui lòng thử lại sau."
            );
            forwardRegistrationForm(request, response);
        }
    }

    private void logout(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession currentSession = request.getSession(false);
        if (currentSession != null) {
            currentSession.invalidate();
        }

        FlashMessages.success(request.getSession(true), "Bạn đã đăng xuất an toàn.");
        redirectHome(request, response);
    }

    private void preserveRegistrationFormValues(
            HttpServletRequest request,
            String fullName,
            String email,
            String phone,
            String address
    ) {
        request.setAttribute("fullName", trim(fullName));
        request.setAttribute("email", trim(email));
        request.setAttribute("phone", trim(phone));
        request.setAttribute("address", trim(address));
    }

    private void forwardLoginForm(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("pageTitle", "Đăng nhập");
        request.setAttribute("activePage", "login");
        request.setAttribute("bodyClass", "auth-page");
        request.getRequestDispatcher("/WEB-INF/views/auth/login.jsp").forward(request, response);
    }

    private void forwardRegistrationForm(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("pageTitle", "Đăng ký");
        request.setAttribute("activePage", "register");
        request.setAttribute("bodyClass", "auth-page");
        request.getRequestDispatcher("/WEB-INF/views/auth/register.jsp").forward(request, response);
    }

    private AuthenticatedUser getAuthenticatedUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object value = session == null
                ? null
                : session.getAttribute(SessionKeys.AUTHENTICATED_USER);
        return value instanceof AuthenticatedUser user ? user : null;
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private void redirectHome(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.sendRedirect(request.getContextPath() + "/home");
    }

    private void redirectLogin(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.sendRedirect(request.getContextPath() + LOGIN_PATH);
    }

    private void redirectAfterLogin(
            HttpServletRequest request,
            HttpServletResponse response,
            UserRole role
    ) throws IOException {
        String destination = role == UserRole.CUSTOMER ? "/home" : "/admin/dashboard";
        response.sendRedirect(request.getContextPath() + destination);
    }
}
