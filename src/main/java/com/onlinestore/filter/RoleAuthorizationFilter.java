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
@WebFilter(
        filterName = "RoleAuthorizationFilter",
        urlPatterns = "/admin/*"
)
public class RoleAuthorizationFilter implements Filter {
    private static final Logger LOGGER = LoggerFactory.getLogger(RoleAuthorizationFilter.class);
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
        AuthenticatedUser authenticatedUser;
        try {
            authenticatedUser = getAuthenticatedUser(httpRequest);
        } catch (DataAccessException exception) {
            LOGGER.error("Không thể kiểm tra phiên đăng nhập. [{} {}]", httpRequest.getMethod(), httpRequest.getServletPath(), exception);
            httpResponse.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return;
        }

        if (authenticatedUser == null) {
            HttpSession session = httpRequest.getSession(true);
            FlashMessages.error(session, "Vui lòng đăng nhập để tiếp tục.");
            httpResponse.sendRedirect(httpRequest.getContextPath() + "/login");
            return;
        }

        if (!RoleAccessPolicy.isAllowed(
                httpRequest.getServletPath(),
                authenticatedUser.getRole()
        )) {
            httpResponse.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        chain.doFilter(request, response);
    }

    private AuthenticatedUser getAuthenticatedUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object value = session == null
                ? null
                : session.getAttribute(SessionKeys.AUTHENTICATED_USER);
        if (!(value instanceof AuthenticatedUser user)) {
            return null;
        }
        AuthenticatedUser current = authenticationService.findActiveUser(user.getId()).orElse(null);
        if (current == null) {
            session.invalidate();
        } else {
            session.setAttribute(SessionKeys.AUTHENTICATED_USER, current);
        }
        return current;
    }
}
