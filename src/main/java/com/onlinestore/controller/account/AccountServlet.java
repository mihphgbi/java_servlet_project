package com.onlinestore.controller.account;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

@WebServlet(name = "AccountServlet", urlPatterns = "/account")
public class AccountServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("pageTitle", "Tài khoản của tôi");
        request.setAttribute("activePage", "account");
        request.setAttribute("bodyClass", "account-page");
        request.getRequestDispatcher("/WEB-INF/views/account/index.jsp").forward(request, response);
    }
}

