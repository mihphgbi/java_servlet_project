package com.onlinestore.controller.cart;

import com.onlinestore.exception.DataAccessException;
import com.onlinestore.listener.ApplicationContextKeys;
import com.onlinestore.model.ShoppingCart;
import com.onlinestore.service.cart.CartService;
import com.onlinestore.service.cart.CartService.CartOperationResult;
import com.onlinestore.util.FlashMessages;
import com.onlinestore.util.SessionKeys;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Set;

@WebServlet(name = "CartServlet", urlPatterns = {CartServlet.CART_PATH, CartServlet.ITEMS_PATH})
public class CartServlet extends HttpServlet {
    private static final Logger LOGGER = LoggerFactory.getLogger(CartServlet.class);
    static final String CART_PATH = "/cart";
    static final String ITEMS_PATH = "/cart/items";
    private static final Set<String> ALLOWED_RETURN_PATHS = Set.of("/home", "/products", CART_PATH);

    private CartService cartService;

    @Override
    public void init() throws ServletException {
        Object service = getServletContext().getAttribute(ApplicationContextKeys.CART_SERVICE);
        if (!(service instanceof CartService)) {
            throw new ServletException("CartService chưa được khởi tạo.");
        }
        cartService = (CartService) service;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!CART_PATH.equals(request.getServletPath())) {
            super.doGet(request, response);
            return;
        }

        request.setAttribute("pageTitle", "Giỏ hàng");
        request.setAttribute("activePage", "cart");
        request.setAttribute("bodyClass", "cart-page");
        try {
            request.setAttribute("cartSummary", cartService.getSummary(getCart(request)));
        } catch (DataAccessException exception) {
            LOGGER.error("Không thể tải giỏ hàng. [{} {}]", request.getMethod(), request.getServletPath(), exception);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return;
        }
        request.getRequestDispatcher("/WEB-INF/views/cart/index.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!ITEMS_PATH.equals(request.getServletPath())) {
            super.doPost(request, response);
            return;
        }

        Long productId = parsePositiveLong(request.getParameter("productId"));
        if (productId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        ShoppingCart cart = getCart(request);
        String action = request.getParameter("action");
        try {
            CartOperationResult result = switch (action == null ? "" : action) {
                case "add" -> cartService.addItem(cart, productId, parseQuantity(request));
                case "update" -> cartService.updateItem(cart, productId, parseQuantity(request));
                case "remove" -> cartService.removeItem(cart, productId);
                default -> null;
            };
            if (result == null) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }
            if (result.isSuccess()) {
                FlashMessages.success(request.getSession(true), result.message());
            } else {
                FlashMessages.error(request.getSession(true), result.message());
            }
        } catch (DataAccessException exception) {
            LOGGER.error("Không thể cập nhật giỏ hàng. [{} {}]", request.getMethod(), request.getServletPath(), exception);
            FlashMessages.error(request.getSession(true), "Giỏ hàng tạm thời chưa thể cập nhật.");
        }

        String returnTo = request.getParameter("returnTo");
        String safeReturnTo = returnTo != null && ALLOWED_RETURN_PATHS.contains(returnTo) ? returnTo : CART_PATH;
        response.sendRedirect(request.getContextPath() + safeReturnTo);
    }

    private ShoppingCart getCart(HttpServletRequest request) {
        HttpSession session = request.getSession(true);
        Object value = session.getAttribute(SessionKeys.SHOPPING_CART);
        if (value instanceof ShoppingCart cart) {
            return cart;
        }
        ShoppingCart cart = new ShoppingCart();
        session.setAttribute(SessionKeys.SHOPPING_CART, cart);
        return cart;
    }

    private int parseQuantity(HttpServletRequest request) {
        try {
            return Integer.parseInt(request.getParameter("quantity"));
        } catch (NumberFormatException exception) {
            LOGGER.warn("Tham số quantity không đúng định dạng số nguyên. [{} {}]",
                    request.getMethod(), request.getServletPath());
            return 0;
        }
    }

    private Long parsePositiveLong(String rawValue) {
        try {
            long value = Long.parseLong(rawValue);
            return value > 0 ? value : null;
        } catch (NumberFormatException exception) {
            LOGGER.warn("Tham số productId không đúng định dạng mã sản phẩm trong giỏ hàng.");
            return null;
        }
    }
}
