package com.onlinestore.filter;

import com.onlinestore.model.AuthenticatedUser;
import com.onlinestore.exception.DataAccessException;
import com.onlinestore.listener.ApplicationContextKeys;
import com.onlinestore.service.auth.AuthenticationService;
import com.onlinestore.util.FlashMessages;
import com.onlinestore.util.SessionKeys;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

@WebFilter(filterName = "AuthenticationFilter", urlPatterns = {"/account", "/account/*"})
public class AuthenticationFilter implements Filter {
    private static final Logger LOGGER = LoggerFactory.getLogger(AuthenticationFilter.class);
    private AuthenticationService authenticationService;

    @Override
    public void init(FilterConfig config) throws ServletException {
        Object service = config.getServletContext().getAttribute(ApplicationContextKeys.AUTHENTICATION_SERVICE);
        if (!(service instanceof AuthenticationService authentication)) {
            throw new ServletException("AuthenticationService chưa được khởi tạo.");
        }
        authenticationService = authentication;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        HttpSession session = httpRequest.getSession(false);
        Object authenticatedUser = session == null
                ? null
                : session.getAttribute(SessionKeys.AUTHENTICATED_USER);

        if (authenticatedUser instanceof AuthenticatedUser user) {
            try {
                AuthenticatedUser current = authenticationService.findActiveUser(user.getId()).orElse(null);
                if (current != null) {
                    session.setAttribute(SessionKeys.AUTHENTICATED_USER, current);
                    chain.doFilter(request, response);
                    return;
                }
                session.invalidate();
            } catch (DataAccessException exception) {
                LOGGER.error("Không thể kiểm tra phiên đăng nhập. [{} {}]", httpRequest.getMethod(), httpRequest.getServletPath(), exception);
                httpResponse.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                return;
            }
        }

        HttpSession messageSession = httpRequest.getSession(true);
        FlashMessages.error(messageSession, "Vui lòng đăng nhập để xem tài khoản của bạn.");
        httpResponse.sendRedirect(httpRequest.getContextPath() + "/login");
    }
}

