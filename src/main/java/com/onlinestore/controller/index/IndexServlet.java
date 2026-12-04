package com.onlinestore.controller.index;

import com.onlinestore.exception.DataAccessException;
import com.onlinestore.listener.ApplicationContextKeys;
import com.onlinestore.service.product.ProductService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;

@WebServlet(
        name = "IndexServlet",
        urlPatterns = {"/home", "/admin/dashboard", "/admin/appearance"}
)
public class IndexServlet extends HttpServlet {
    private static final Logger LOGGER = LoggerFactory.getLogger(IndexServlet.class);
    private static final int LANDING_PRODUCT_LIMIT = 12;
    private ProductService productService;

    @Override
    public void init() throws ServletException {
        Object service = getServletContext().getAttribute(ApplicationContextKeys.PRODUCT_SERVICE);
        if (!(service instanceof ProductService)) {
            throw new ServletException("ProductService chưa được khởi tạo.");
        }
        productService = (ProductService) service;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if ("/home".equals(request.getServletPath())) {
            showHome(request, response);
            return;
        }

        switch (request.getServletPath()) {
            case "/admin/appearance" -> showAdminPage(
                    request, response,
                    "Quản lý giao diện", "appearanceManagement",
                    "/WEB-INF/views/management/appearance.jsp"
            );
            default -> showAdminPage(
                    request, response,
                    "Tổng quan", "adminDashboard",
                    "/WEB-INF/views/management/dashboard.jsp"
            );
        }
    }

    private void showHome(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("pageTitle", "Trang chủ");
        request.setAttribute("activePage", "home");
        request.setAttribute("bodyClass", "storefront-page");

        try {
            request.setAttribute("products", productService.getLandingProducts(LANDING_PRODUCT_LIMIT));
        } catch (DataAccessException exception) {
            LOGGER.error("Không thể tải sản phẩm trên trang chủ. [{} {}]", request.getMethod(), request.getServletPath(), exception);
            request.setAttribute("products", List.of());
            request.setAttribute("databaseUnavailable", true);
        }

        request.getRequestDispatcher("/WEB-INF/views/home.jsp").forward(request, response);
    }

    private void showAdminPage(
            HttpServletRequest request,
            HttpServletResponse response,
            String pageTitle,
            String activePage,
            String view
    ) throws ServletException, IOException {
        request.setAttribute("pageTitle", pageTitle);
        request.setAttribute("activePage", activePage);
        request.getRequestDispatcher(view).forward(request, response);
    }
}
