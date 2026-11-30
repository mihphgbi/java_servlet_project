package com.onlinestore.controller.auth;

import com.onlinestore.exception.DataAccessException;
import com.onlinestore.exception.EmailDeliveryException;
import com.onlinestore.listener.ApplicationContextKeys;
import com.onlinestore.service.RegistrationResult;
import com.onlinestore.service.RegistrationService;
import com.onlinestore.service.RegistrationStatus;
import com.onlinestore.util.FlashMessages;
import com.onlinestore.util.SessionKeys;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

@WebServlet(name = "RegisterServlet", urlPatterns = "/register")
public class RegisterServlet extends HttpServlet {
    private RegistrationService registrationService;

    @Override
    public void init() throws ServletException {
        Object service = getServletContext().getAttribute(ApplicationContextKeys.REGISTRATION_SERVICE);
        if (!(service instanceof RegistrationService)) {
            throw new ServletException("RegistrationService chưa được khởi tạo.");
        }
        registrationService = (RegistrationService) service;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (getAuthenticatedUser(request) != null) {
            response.sendRedirect(request.getContextPath() + "/home");
            return;
        }
        showRegistrationForm(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (getAuthenticatedUser(request) != null) {
            response.sendRedirect(request.getContextPath() + "/home");
            return;
        }

        String fullName = request.getParameter("fullName");
        String email = request.getParameter("email");
        String phone = request.getParameter("phone");
        String address = request.getParameter("address");
        preserveFormValues(request, fullName, email, phone, address);

        try {
            RegistrationResult result = registrationService.register(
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
                        "Đăng ký thành công. Hãy mở email Serein vừa gửi để xác minh tài khoản."
                );
                response.sendRedirect(request.getContextPath() + "/login");
                return;
            }

            request.setAttribute("validationErrors", result.validationErrors());
            response.setStatus(result.status() == RegistrationStatus.EMAIL_ALREADY_EXISTS
                    ? HttpServletResponse.SC_CONFLICT
                    : HttpServletResponse.SC_BAD_REQUEST);
            showRegistrationForm(request, response);
        } catch (EmailDeliveryException exception) {
            getServletContext().log("Không thể gửi email xác minh sau đăng ký.", exception);
            HttpSession session = request.getSession(true);
            session.setAttribute(SessionKeys.PENDING_VERIFICATION_EMAIL, trim(email));
            FlashMessages.error(
                    session,
                    "Tài khoản đã được tạo nhưng email xác minh chưa gửi được. Vui lòng thử gửi lại."
            );
            response.sendRedirect(request.getContextPath() + "/email-verifications/resend");
        } catch (DataAccessException exception) {
            getServletContext().log("Không thể xử lý đăng ký do lỗi dữ liệu.", exception);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute(
                    "registrationError",
                    "Hệ thống đăng ký đang tạm gián đoạn. Vui lòng thử lại sau."
            );
            showRegistrationForm(request, response);
        }
    }

    private void preserveFormValues(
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

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private void showRegistrationForm(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("pageTitle", "Đăng ký");
        request.setAttribute("activePage", "register");
        request.setAttribute("bodyClass", "auth-page");
        request.getRequestDispatcher("/WEB-INF/views/auth/register.jsp").forward(request, response);
    }

    private Object getAuthenticatedUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? null : session.getAttribute(SessionKeys.AUTHENTICATED_USER);
    }
}
