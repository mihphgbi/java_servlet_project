package com.onlinestore.controller.auth;

import com.onlinestore.util.FlashMessages;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

@WebServlet(name = "LogoutServlet", urlPatterns = "/logout")
public class LogoutServlet extends HttpServlet {
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession currentSession = request.getSession(false);
        if (currentSession != null) {
            currentSession.invalidate();
        }

        HttpSession messageSession = request.getSession(true);
        FlashMessages.success(messageSession, "Bạn đã đăng xuất an toàn.");
        response.sendRedirect(request.getContextPath() + "/home");
    }
}

