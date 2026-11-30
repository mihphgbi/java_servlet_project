package com.onlinestore.controller.auth;

import com.onlinestore.exception.DataAccessException;
import com.onlinestore.exception.EmailDeliveryException;
import com.onlinestore.listener.ApplicationContextKeys;
import com.onlinestore.service.EmailVerificationService;
import com.onlinestore.util.FlashMessages;
import com.onlinestore.util.SessionKeys;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

@WebServlet(
        name = "EmailVerificationResendServlet",
        urlPatterns = "/email-verifications/resend"
)
public class EmailVerificationResendServlet extends HttpServlet {
    private EmailVerificationService emailVerificationService;

    @Override
    public void init() throws ServletException {
        Object service = getServletContext().getAttribute(
                ApplicationContextKeys.EMAIL_VERIFICATION_SERVICE
        );
        if (!(service instanceof EmailVerificationService)) {
            throw new ServletException("EmailVerificationService chưa được khởi tạo.");
        }
        emailVerificationService = (EmailVerificationService) service;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (isAuthenticated(request)) {
            response.sendRedirect(request.getContextPath() + "/home");
            return;
        }
        exposePendingEmail(request);
        showResendForm(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (isAuthenticated(request)) {
            response.sendRedirect(request.getContextPath() + "/home");
            return;
        }

        String email = trim(request.getParameter("email"));
        request.setAttribute("email", email);
        try {
            emailVerificationService.resend(email);
            FlashMessages.success(
                    request.getSession(true),
                    "Nếu email thuộc một tài khoản chưa xác minh, Serein sẽ gửi một liên kết mới."
            );
            response.sendRedirect(request.getContextPath() + "/login");
        } catch (EmailDeliveryException exception) {
            getServletContext().log("Không thể gửi lại email xác minh.", exception);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute(
                    "resendError",
                    "Chưa thể gửi email lúc này. Vui lòng kiểm tra cấu hình SMTP hoặc thử lại sau."
            );
            showResendForm(request, response);
        } catch (DataAccessException exception) {
            getServletContext().log("Không thể gửi lại email xác minh do lỗi dữ liệu.", exception);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute(
                    "resendError",
                    "Hệ thống xác minh đang tạm gián đoạn. Vui lòng thử lại sau."
            );
            showResendForm(request, response);
        }
    }

    private void exposePendingEmail(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return;
        }
        Object email = session.getAttribute(SessionKeys.PENDING_VERIFICATION_EMAIL);
        if (email instanceof String value) {
            request.setAttribute("email", value);
            session.removeAttribute(SessionKeys.PENDING_VERIFICATION_EMAIL);
        }
    }

    private void showResendForm(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("pageTitle", "Gửi lại email xác minh");
        request.setAttribute("bodyClass", "auth-page");
        request.getRequestDispatcher("/WEB-INF/views/auth/resend-verification.jsp")
                .forward(request, response);
    }

    private boolean isAuthenticated(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null && session.getAttribute(SessionKeys.AUTHENTICATED_USER) != null;
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
