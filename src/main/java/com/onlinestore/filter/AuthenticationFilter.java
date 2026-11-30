package com.onlinestore.filter;

import com.onlinestore.model.AuthenticatedUser;
import com.onlinestore.util.FlashMessages;
import com.onlinestore.util.SessionKeys;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

@WebFilter(filterName = "AuthenticationFilter", urlPatterns = {"/account", "/account/*"})
public class AuthenticationFilter implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        HttpSession session = httpRequest.getSession(false);
        Object authenticatedUser = session == null
                ? null
                : session.getAttribute(SessionKeys.AUTHENTICATED_USER);

        if (authenticatedUser instanceof AuthenticatedUser) {
            chain.doFilter(request, response);
            return;
        }

        HttpSession messageSession = httpRequest.getSession(true);
        FlashMessages.error(messageSession, "Vui lòng đăng nhập để xem tài khoản của bạn.");
        httpResponse.sendRedirect(httpRequest.getContextPath() + "/login");
    }
}

