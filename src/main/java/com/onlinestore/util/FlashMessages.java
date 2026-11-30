package com.onlinestore.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

public final class FlashMessages {
    private static final String SUCCESS_KEY = "flash.success";
    private static final String ERROR_KEY = "flash.error";

    private FlashMessages() {
    }

    public static void success(HttpSession session, String message) {
        session.setAttribute(SUCCESS_KEY, message);
    }

    public static void error(HttpSession session, String message) {
        session.setAttribute(ERROR_KEY, message);
    }

    public static void expose(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return;
        }

        moveToRequest(session, request, SUCCESS_KEY, "flashSuccess");
        moveToRequest(session, request, ERROR_KEY, "flashError");
    }

    private static void moveToRequest(
            HttpSession session,
            HttpServletRequest request,
            String sessionKey,
            String requestKey
    ) {
        Object message = session.getAttribute(sessionKey);
        if (message != null) {
            request.setAttribute(requestKey, message);
            session.removeAttribute(sessionKey);
        }
    }
}

