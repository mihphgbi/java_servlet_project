package com.onlinestore.filter;

import com.onlinestore.util.CsrfTokenManager;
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
import java.util.Set;

@WebFilter(filterName = "CsrfProtectionFilter", urlPatterns = "/*")
public class CsrfProtectionFilter implements Filter {
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (!(request instanceof HttpServletRequest httpRequest)
                || !(response instanceof HttpServletResponse httpResponse)) {
            chain.doFilter(request, response);
            return;
        }

        if (SAFE_METHODS.contains(httpRequest.getMethod())) {
            if (!isStaticAsset(httpRequest)) {
                HttpSession session = httpRequest.getSession(true);
                httpRequest.setAttribute(
                        CsrfTokenManager.REQUEST_ATTRIBUTE,
                        CsrfTokenManager.getOrCreate(session)
                );
            }
            chain.doFilter(request, response);
            return;
        }

        HttpSession session = httpRequest.getSession(false);
        String submittedToken;
        try {
            submittedToken = httpRequest.getParameter(CsrfTokenManager.PARAMETER_NAME);
        } catch (IllegalStateException exception) {
            httpResponse.sendError(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
            return;
        }
        if (!CsrfTokenManager.isValid(session, submittedToken)) {
            httpResponse.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        httpRequest.setAttribute(CsrfTokenManager.REQUEST_ATTRIBUTE, CsrfTokenManager.getOrCreate(session));
        chain.doFilter(request, response);
    }

    private boolean isStaticAsset(HttpServletRequest request) {
        String requestUri = request.getRequestURI();
        String contextPath = request.getContextPath();
        return requestUri.startsWith(contextPath + "/assets/")
                || requestUri.startsWith(contextPath + "/product-images/");
    }
}

