package com.onlinestore.controller.product;

import com.onlinestore.exception.ProductImageStorageException;
import com.onlinestore.listener.ApplicationContextKeys;
import com.onlinestore.service.product.storage.ProductImageStorage;
import com.onlinestore.service.product.storage.ProductImageStorage.StoredImageContent;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Optional;

@WebServlet(name = "ProductImageServlet", urlPatterns = "/product-images/*")
public class ProductImageServlet extends HttpServlet {
    private static final Logger LOGGER = LoggerFactory.getLogger(ProductImageServlet.class);
    private ProductImageStorage imageStorage;

    @Override
    public void init() throws ServletException {
        Object storage = getServletContext().getAttribute(ApplicationContextKeys.PRODUCT_IMAGE_STORAGE);
        if (!(storage instanceof ProductImageStorage productImageStorage)) {
            throw new ServletException("ProductImageStorage chưa được khởi tạo.");
        }
        imageStorage = productImageStorage;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String pathInfo = request.getPathInfo();
        String storageKey = pathInfo == null || pathInfo.length() <= 1 ? null : pathInfo.substring(1);
        try {
            Optional<StoredImageContent> storedContent = imageStorage.open(storageKey);
            if (storedContent.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            try (StoredImageContent content = storedContent.get()) {
                response.setContentType(content.contentType());
                response.setContentLengthLong(content.sizeBytes());
                response.setHeader("Cache-Control", "public, max-age=31536000, immutable");
                response.setHeader("X-Content-Type-Options", "nosniff");
                content.inputStream().transferTo(response.getOutputStream());
            }
        } catch (ProductImageStorageException exception) {
            LOGGER.error("Không thể phục vụ ảnh sản phẩm.", exception);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
    }
}
