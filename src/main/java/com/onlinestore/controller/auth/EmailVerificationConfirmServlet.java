package com.onlinestore.controller.auth;

import com.onlinestore.exception.DataAccessException;
import com.onlinestore.listener.ApplicationContextKeys;
import com.onlinestore.service.EmailVerificationService;
import com.onlinestore.service.EmailVerificationStatus;
import com.onlinestore.util.FlashMessages;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

@WebServlet(
        name = "EmailVerificationConfirmServlet",
        urlPatterns = "/email-verifications/confirm"
)
public class EmailVerificationConfirmServlet extends HttpServlet {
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
        showConfirmationPage(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            EmailVerificationStatus status = emailVerificationService.verify(
                    request.getParameter("token")
            );
            if (status == EmailVerificationStatus.VERIFIED) {
                FlashMessages.success(
                        request.getSession(true),
                        "Email đã được xác minh. Bạn có thể đăng nhập ngay bây giờ."
                );
                response.sendRedirect(request.getContextPath() + "/login");
                return;
            }

            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            request.setAttribute("verificationFailed", true);
            showConfirmationPage(request, response);
        } catch (DataAccessException exception) {
            getServletContext().log("Không thể xác minh email do lỗi dữ liệu.", exception);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute("verificationUnavailable", true);
            showConfirmationPage(request, response);
        }
    }

    private void showConfirmationPage(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("pageTitle", "Xác minh email");
        request.setAttribute("bodyClass", "auth-page");
        request.getRequestDispatcher("/WEB-INF/views/auth/verify-email.jsp")
                .forward(request, response);
    }
}
