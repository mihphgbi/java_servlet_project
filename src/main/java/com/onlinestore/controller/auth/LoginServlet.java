package com.onlinestore.controller.auth;

import com.onlinestore.exception.DataAccessException;
import com.onlinestore.listener.ApplicationContextKeys;
import com.onlinestore.service.AuthenticationResult;
import com.onlinestore.service.AuthenticationService;
import com.onlinestore.service.AuthenticationStatus;
import com.onlinestore.util.CsrfTokenManager;
import com.onlinestore.util.FlashMessages;
import com.onlinestore.util.SessionKeys;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

@WebServlet(name = "LoginServlet", urlPatterns = "/login")
public class LoginServlet extends HttpServlet {
    private AuthenticationService authenticationService;

    @Override
    public void init() throws ServletException {
        Object service = getServletContext().getAttribute(ApplicationContextKeys.AUTHENTICATION_SERVICE);
        if (!(service instanceof AuthenticationService)) {
            throw new ServletException("AuthenticationService chưa được khởi tạo.");
        }
        authenticationService = (AuthenticationService) service;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (getAuthenticatedUser(request) != null) {
            response.sendRedirect(request.getContextPath() + "/home");
            return;
        }
        showLoginForm(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String email = request.getParameter("email");
        String password = request.getParameter("password");
        request.setAttribute("email", email == null ? "" : email.trim());

        try {
            AuthenticationResult result = authenticationService.authenticate(email, password);
            if (result.isSuccess()) {
                HttpSession session = request.getSession(true);
                request.changeSessionId();
                session.setAttribute(SessionKeys.AUTHENTICATED_USER, result.user());
                CsrfTokenManager.rotate(session);
                FlashMessages.success(session, "Chào mừng bạn quay lại, " + result.user().getFullName() + "!");
                response.sendRedirect(request.getContextPath() + "/home");
                return;
            }

            applyFailure(request, response, result);
            showLoginForm(request, response);
        } catch (DataAccessException exception) {
            getServletContext().log("Không thể xử lý đăng nhập do lỗi dữ liệu.", exception);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute("loginError", "Hệ thống đăng nhập đang tạm gián đoạn. Vui lòng thử lại sau.");
            showLoginForm(request, response);
        }
    }

    private void applyFailure(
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
                request.setAttribute("loginError", "Tài khoản đã bị khóa. Vui lòng liên hệ quản trị viên.");
            }
            case ACCOUNT_INACTIVE -> {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                request.setAttribute("loginError", "Tài khoản hiện không hoạt động.");
            }
            case EMAIL_UNVERIFIED -> {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                request.setAttribute("loginError", "Email chưa được xác minh nên chưa thể đăng nhập.");
            }
            default -> throw new IllegalStateException("Trạng thái đăng nhập không hợp lệ: " + status);
        }
    }

    private void showLoginForm(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("pageTitle", "Đăng nhập");
        request.setAttribute("activePage", "login");
        request.setAttribute("bodyClass", "auth-page");
        request.getRequestDispatcher("/WEB-INF/views/auth/login.jsp").forward(request, response);
    }

    private Object getAuthenticatedUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? null : session.getAttribute(SessionKeys.AUTHENTICATED_USER);
    }
}

