package com.onlinestore.controller.product;

import com.onlinestore.exception.DataAccessException;
import com.onlinestore.listener.ApplicationContextKeys;
import com.onlinestore.model.AuthenticatedUser;
import com.onlinestore.model.Product;
import com.onlinestore.model.ProductImageUpload;
import com.onlinestore.model.ProductStatus;
import com.onlinestore.model.UserRole;
import com.onlinestore.service.product.ProductService;
import com.onlinestore.service.product.ProductService.ProductMutationResult;
import com.onlinestore.service.product.ProductService.ProductMutationStatus;
import com.onlinestore.util.FlashMessages;
import com.onlinestore.util.SessionKeys;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@WebServlet(
        name = "ProductServlet",
        urlPatterns = {
                "/products",
                "/admin/products", "/admin/products/new", "/admin/products/edit", "/admin/products/archive",
                "/admin/products/delete"
        }
)
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize = 6L * 1024 * 1024,
        maxRequestSize = 7L * 1024 * 1024
)
public class ProductServlet extends HttpServlet {
    private static final Logger LOGGER = LoggerFactory.getLogger(ProductServlet.class);
    private static final int DEFAULT_LIMIT = 24;

    private ProductService productService;

    @Override
    public void init() throws ServletException {
        Object service = getServletContext().getAttribute(ApplicationContextKeys.PRODUCT_SERVICE);
        if (!(service instanceof ProductService products)) {
            throw new ServletException("ProductService chưa được khởi tạo.");
        }
        productService = products;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if ("/products".equals(request.getServletPath())) {
            showCatalog(request, response);
            return;
        }

        try {
            switch (managementAction(request)) {
                case "list" -> showManagementList(request, response);
                case "new" -> showCreateForm(request, response);
                case "edit" -> showEditForm(request, response);
                default -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (DataAccessException exception) {
            LOGGER.error("Không thể tải khu vực quản lý sản phẩm. [{} {}]", request.getMethod(), request.getServletPath(), exception);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if ("/products".equals(request.getServletPath())) {
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }

        try {
            switch (managementAction(request)) {
                case "new" -> create(request, response);
                case "edit" -> update(request, response);
                case "archive" -> archive(request, response);
                case "delete" -> delete(request, response);
                default -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (DataAccessException exception) {
            LOGGER.error("Không thể cập nhật sản phẩm. [{} {}]", request.getMethod(), request.getServletPath(), exception);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        } catch (InvalidImageUploadException exception) {
            boolean editing = "edit".equals(managementAction(request));
            handleMutationFailure(request, response,
                    ProductMutationResult.invalid(Map.of("image", exception.getMessage())),
                    editing, editing ? parsePositiveLong(request.getParameter("id")) : null);
        } catch (IllegalStateException exception) {
            LOGGER.warn("Yêu cầu upload ảnh sản phẩm vượt giới hạn cho phép.");
            response.sendError(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
        }
    }

    private void showCatalog(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("pageTitle", "Sản phẩm");
        request.setAttribute("activePage", "products");
        request.setAttribute("bodyClass", "catalog-page");

        try {
            request.setAttribute("products", productService.getLatestProducts(DEFAULT_LIMIT));
        } catch (DataAccessException exception) {
            LOGGER.error("Không thể tải trang sản phẩm. [{} {}]", request.getMethod(), request.getServletPath(), exception);
            request.setAttribute("products", List.of());
            request.setAttribute("databaseUnavailable", true);
        }

        request.getRequestDispatcher("/WEB-INF/views/products/list.jsp").forward(request, response);
    }

    private void showManagementList(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        setManagementAttributes(request, "Quản lý sản phẩm");
        AuthenticatedUser actor = authenticatedUser(request);
        List<Product> products = productService.getProducts(actor);
        request.setAttribute("products", products);
        request.setAttribute("categories", productService.getCategories());
        request.setAttribute("statusOptions", Arrays.stream(ProductStatus.values())
                .filter(status -> status != ProductStatus.DELETED)
                .toList());
        if (actor.getRole() == UserRole.ADMIN) {
            request.setAttribute(
                    "productAuditLogsByProduct",
                    productService.getAuditLogsByProduct(actor, products)
            );
        }
        request.getRequestDispatcher("/WEB-INF/views/management/products.jsp").forward(request, response);
    }

    private void showCreateForm(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("selectedStatus", ProductStatus.DRAFT.name());
        showManagementForm(request, response, false, null);
    }

    private void showEditForm(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Long productId = parsePositiveLong(request.getParameter("id"));
        if (productId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        Optional<Product> product = productService.findProduct(
                authenticatedUser(request),
                productId
        );
        if (product.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        populateFromProduct(request, product.get());
        showManagementForm(request, response, true, productId);
    }

    private void create(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        preserveForm(request);
        ProductImageUpload upload = readImageUpload(request);
        ProductMutationResult result = productService.create(
                authenticatedUser(request),
                request.getParameter("categoryId"),
                request.getParameter("sku"),
                request.getParameter("name"),
                request.getParameter("description"),
                request.getParameter("price"),
                request.getParameter("stockQuantity"),
                request.getParameter("status"),
                request.getParameter("featured") != null,
                upload
        );
        if (result.isSuccess()) {
            FlashMessages.success(request.getSession(true), "Đã tạo sản phẩm.");
            redirectToEditForm(request, response, result.productId());
            return;
        }
        handleMutationFailure(request, response, result, false, null);
    }

    private void update(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Long productId = parsePositiveLong(request.getParameter("id"));
        if (productId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        preserveForm(request);
        boolean inline = "true".equals(request.getParameter("inline"));
        ProductImageUpload upload = inline ? null : readImageUpload(request);
        ProductMutationResult result = productService.update(
                authenticatedUser(request),
                productId,
                request.getParameter("categoryId"),
                request.getParameter("sku"),
                request.getParameter("name"),
                request.getParameter("description"),
                request.getParameter("price"),
                request.getParameter("stockQuantity"),
                request.getParameter("status"),
                request.getParameter("featured") != null,
                !inline && request.getParameter("removeImage") != null,
                upload
        );
        if (result.isSuccess()) {
            FlashMessages.success(request.getSession(true), "Đã cập nhật sản phẩm.");
            if (inline) {
                redirectToManagementList(request, response);
            } else {
                redirectToEditForm(request, response, productId);
            }
            return;
        }
        handleMutationFailure(request, response, result, true, productId);
    }

    private void archive(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Long productId = parsePositiveLong(request.getParameter("id"));
        if (productId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        ProductMutationResult result = productService.archive(authenticatedUser(request), productId);
        if (result.status() == ProductMutationStatus.FORBIDDEN) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (result.status() == ProductMutationStatus.NOT_FOUND) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        FlashMessages.success(request.getSession(true), "Đã chuyển sản phẩm sang trạng thái ngừng bán.");
        redirectToManagementList(request, response);
    }

    private void delete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Long productId = parsePositiveLong(request.getParameter("id"));
        if (productId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        ProductMutationResult result = productService.delete(authenticatedUser(request), productId);
        if (result.status() == ProductMutationStatus.FORBIDDEN) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (result.status() == ProductMutationStatus.NOT_FOUND) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        FlashMessages.success(request.getSession(true), "Đã xóa sản phẩm khỏi danh sách.");
        redirectToManagementList(request, response);
    }

    private void handleMutationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            ProductMutationResult result,
            boolean editing,
            Long productId
    ) throws ServletException, IOException {
        if (result.status() == ProductMutationStatus.FORBIDDEN) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (result.status() == ProductMutationStatus.NOT_FOUND) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        request.setAttribute("validationErrors", result.validationErrors());
        response.setStatus(switch (result.status()) {
            case DUPLICATE -> HttpServletResponse.SC_CONFLICT;
            case UPLOAD_FAILED -> HttpServletResponse.SC_SERVICE_UNAVAILABLE;
            default -> HttpServletResponse.SC_BAD_REQUEST;
        });
        if (editing && "true".equals(request.getParameter("inline"))) {
            request.setAttribute("editingProductId", productId);
            showManagementList(request, response);
        } else {
            showManagementForm(request, response, editing, productId);
        }
    }

    private void showManagementForm(
            HttpServletRequest request,
            HttpServletResponse response,
            boolean editing,
            Long productId
    ) throws ServletException, IOException {
        setManagementAttributes(request, editing ? "Sửa sản phẩm" : "Thêm sản phẩm");
        request.setAttribute("editing", editing);
        request.setAttribute("productId", productId);
        request.setAttribute("categories", productService.getCategories());
        request.setAttribute("statusOptions", Arrays.stream(ProductStatus.values())
                .filter(status -> status != ProductStatus.DELETED)
                .toList());
        request.setAttribute("maxImageSizeMb", ProductService.MAX_IMAGE_SIZE_BYTES / (1024 * 1024));
        if (editing && productId != null) {
            Optional<Product> product = productService.findProduct(authenticatedUser(request), productId);
            if (product.isPresent()) {
                request.setAttribute("currentImageUrl", product.get().getImageUrl());
            }
        }
        request.getRequestDispatcher("/WEB-INF/views/management/product-form.jsp")
                .forward(request, response);
    }

    private void setManagementAttributes(HttpServletRequest request, String pageTitle) {
        AuthenticatedUser actor = authenticatedUser(request);
        request.setAttribute("pageTitle", pageTitle);
        request.setAttribute("activePage", "productManagement");
        request.setAttribute("isAdmin", actor.getRole() == UserRole.ADMIN);
        request.setAttribute("productManagementBase", managementBase(request));
    }

    private void populateFromProduct(HttpServletRequest request, Product product) {
        request.setAttribute("selectedCategoryId", Long.toString(product.getCategoryId()));
        request.setAttribute("sku", product.getSku());
        request.setAttribute("name", product.getName());
        request.setAttribute("description", product.getDescription());
        request.setAttribute("price", product.getPrice().toPlainString());
        request.setAttribute("stockQuantity", Integer.toString(product.getStockQuantity()));
        request.setAttribute("selectedStatus", product.getStatus().name());
        request.setAttribute("featured", product.isFeatured());
    }

    private void preserveForm(HttpServletRequest request) {
        request.setAttribute("selectedCategoryId", trim(request.getParameter("categoryId")));
        request.setAttribute("sku", trim(request.getParameter("sku")));
        request.setAttribute("name", trim(request.getParameter("name")));
        request.setAttribute("description", trim(request.getParameter("description")));
        request.setAttribute("price", trim(request.getParameter("price")));
        request.setAttribute("stockQuantity", trim(request.getParameter("stockQuantity")));
        request.setAttribute("removeImage", request.getParameter("removeImage") != null);
        request.setAttribute("selectedStatus", trim(request.getParameter("status")));
        request.setAttribute("featured", request.getParameter("featured") != null);
    }

    private String managementAction(HttpServletRequest request) {
        String path = request.getServletPath();
        if (path.endsWith("/new")) {
            return "new";
        }
        if (path.endsWith("/edit")) {
            return "edit";
        }
        if (path.endsWith("/archive")) {
            return "archive";
        }
        if (path.endsWith("/delete")) {
            return "delete";
        }
        return path.endsWith("/products") ? "list" : "unknown";
    }

    private String managementBase(HttpServletRequest request) {
        return "/admin/products";
    }

    private void redirectToManagementList(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.sendRedirect(request.getContextPath() + managementBase(request));
    }

    private void redirectToEditForm(HttpServletRequest request, HttpServletResponse response, long productId)
            throws IOException {
        response.sendRedirect(request.getContextPath() + managementBase(request) + "/edit?id=" + productId);
    }

    private ProductImageUpload readImageUpload(HttpServletRequest request)
            throws IOException, ServletException {
        Collection<Part> parts = request.getParts();
        if (parts == null || parts.isEmpty()) {
            return null;
        }
        Part imagePart = null;
        for (Part part : parts) {
            if (!"image".equals(part.getName()) || part.getSubmittedFileName() == null
                    || part.getSubmittedFileName().isBlank()) {
                continue;
            }
            if (imagePart != null) {
                throw new InvalidImageUploadException("Mỗi sản phẩm chỉ được tải lên 1 ảnh.");
            }
            imagePart = part;
        }
        if (imagePart == null) {
            return null;
        }
        try (InputStream inputStream = imagePart.getInputStream()) {
            return new ProductImageUpload(
                    imagePart.getSubmittedFileName(),
                    imagePart.getContentType(),
                    inputStream.readNBytes(ProductService.MAX_IMAGE_SIZE_BYTES + 1)
            );
        }
    }

    private static class InvalidImageUploadException extends ServletException {
        private InvalidImageUploadException(String message) {
            super(message);
        }
    }

    private AuthenticatedUser authenticatedUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return (AuthenticatedUser) session.getAttribute(SessionKeys.AUTHENTICATED_USER);
    }

    private Long parsePositiveLong(String rawValue) {
        try {
            long value = Long.parseLong(trim(rawValue));
            return value > 0 ? value : null;
        } catch (NumberFormatException exception) {
            LOGGER.warn("Tham số id không đúng định dạng mã sản phẩm.");
            return null;
        }
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
