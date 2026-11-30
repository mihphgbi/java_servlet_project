package com.onlinestore.controller.product;

import com.onlinestore.exception.DataAccessException;
import com.onlinestore.listener.ApplicationContextKeys;
import com.onlinestore.service.ProductService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

@WebServlet(name = "ProductListServlet", urlPatterns = "/products")
public class ProductListServlet extends HttpServlet {
    private static final int DEFAULT_LIMIT = 24;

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
        request.setAttribute("pageTitle", "Sản phẩm");
        request.setAttribute("activePage", "products");
        request.setAttribute("bodyClass", "catalog-page");

        try {
            request.setAttribute("products", productService.getLatestProducts(DEFAULT_LIMIT));
        } catch (DataAccessException exception) {
            getServletContext().log("Không thể tải trang sản phẩm.", exception);
            request.setAttribute("products", List.of());
            request.setAttribute("databaseUnavailable", true);
        }

        request.getRequestDispatcher("/WEB-INF/views/products/list.jsp").forward(request, response);
    }
}

