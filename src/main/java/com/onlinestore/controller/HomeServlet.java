package com.onlinestore.controller;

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

@WebServlet(name = "HomeServlet", urlPatterns = "/home")
public class HomeServlet extends HttpServlet {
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
        request.setAttribute("pageTitle", "Trang chủ");
        request.setAttribute("activePage", "home");
        request.setAttribute("bodyClass", "storefront-page");

        try {
            request.setAttribute("products", productService.getLatestProducts(6));
        } catch (DataAccessException exception) {
            getServletContext().log("Không thể tải sản phẩm trên trang chủ.", exception);
            request.setAttribute("products", List.of());
            request.setAttribute("databaseUnavailable", true);
        }

        request.getRequestDispatcher("/WEB-INF/views/home.jsp").forward(request, response);
    }
}

