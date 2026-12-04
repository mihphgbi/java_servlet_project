package com.onlinestore.controller.product;

import com.onlinestore.listener.ApplicationContextKeys;
import com.onlinestore.model.AuthenticatedUser;
import com.onlinestore.model.Category;
import com.onlinestore.model.Product;
import com.onlinestore.model.ProductAuditLog;
import com.onlinestore.model.ProductImageUpload;
import com.onlinestore.model.ProductStatus;
import com.onlinestore.model.UserRole;
import com.onlinestore.service.product.ProductService;
import com.onlinestore.service.product.ProductService.ProductMutationResult;
import com.onlinestore.util.SessionKeys;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletConfig;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductServletTest {
    @Test
    void inlineValidationFailureReturnsToTheSameRowWithSubmittedValues() throws Exception {
        Fixture fixture = new Fixture();
        fixture.result = ProductMutationResult.invalid(Map.of("price", "Giá không hợp lệ."));
        fixture.parameters.put("name", "Tên vừa sửa");
        fixture.parameters.put("price", "-10");
        fixture.parameters.put("categoryId", "invalid-category");

        fixture.servlet.doPost(fixture.request, fixture.response);

        assertEquals(400, fixture.statusCode);
        assertEquals("/WEB-INF/views/management/products.jsp", fixture.forwardedPath);
        assertEquals(5L, fixture.attributes.get("editingProductId"));
        assertEquals("Tên vừa sửa", fixture.attributes.get("name"));
        assertEquals("-10", fixture.attributes.get("price"));
        assertEquals("invalid-category", fixture.attributes.get("selectedCategoryId"));
        assertEquals(Map.of("price", "Giá không hợp lệ."), fixture.attributes.get("validationErrors"));
        assertFalse(((List<?>) fixture.attributes.get("statusOptions")).contains(ProductStatus.DELETED));
    }

    @Test
    void inlineDuplicateSkuKeepsEditingTheRowWithConflictStatus() throws Exception {
        Fixture fixture = new Fixture();
        fixture.result = ProductMutationResult.duplicate();
        fixture.parameters.put("sku", "DUPLICATE-SKU");
        fixture.servlet.doPost(fixture.request, fixture.response);
        assertEquals(409, fixture.statusCode);
        assertEquals("/WEB-INF/views/management/products.jsp", fixture.forwardedPath);
        assertEquals("DUPLICATE-SKU", fixture.attributes.get("sku"));
    }

    @Test
    void successfulInlineUpdateRedirectsToList() throws Exception {
        Fixture fixture = new Fixture();
        fixture.servlet.doPost(fixture.request, fixture.response);
        assertEquals("/store/admin/products", fixture.redirectedPath);
        assertNull(fixture.forwardedPath);
    }

    @Test
    void forbiddenAndMissingProductsKeepTheirHttpStatus() throws Exception {
        for (ProductMutationResult result : List.of(ProductMutationResult.forbidden(), ProductMutationResult.notFound())) {
            Fixture fixture = new Fixture();
            fixture.result = result;
            fixture.servlet.doPost(fixture.request, fixture.response);
            assertEquals(result.status() == ProductService.ProductMutationStatus.FORBIDDEN ? 403 : 404, fixture.statusCode);
            assertNull(fixture.forwardedPath);
            assertNull(fixture.redirectedPath);
        }
    }

    @Test
    void existingEditFormStillHandlesRequestsWithoutInlineFlag() throws Exception {
        Fixture fixture = new Fixture();
        fixture.parameters.remove("inline");
        fixture.result = ProductMutationResult.invalid(Map.of("name", "Tên không hợp lệ."));
        fixture.servlet.doPost(fixture.request, fixture.response);
        assertEquals("/WEB-INF/views/management/product-form.jsp", fixture.forwardedPath);
        assertNull(fixture.attributes.get("editingProductId"));
    }

    @Test
    void editPassesSingleUploadedImageToService() throws Exception {
        Fixture fixture = new Fixture();
        fixture.parameters.remove("inline");
        fixture.parts = List.of(imagePart("cover.png"));

        fixture.servlet.doPost(fixture.request, fixture.response);

        assertEquals("cover.png", fixture.upload.originalFilename());
        assertEquals("image/png", fixture.upload.contentType());
        assertEquals("/store/admin/products/edit?id=5", fixture.redirectedPath);
    }

    @Test
    void rejectsMultipleUploadPartsBeforeCallingService() throws Exception {
        Fixture fixture = new Fixture();
        fixture.parameters.remove("inline");
        fixture.parts = List.of(imagePart("first.png"), imagePart("second.png"));

        fixture.servlet.doPost(fixture.request, fixture.response);

        assertFalse(fixture.updateCalled);
        assertEquals(400, fixture.statusCode);
        assertEquals("/WEB-INF/views/management/product-form.jsp", fixture.forwardedPath);
        assertEquals(Map.of("image", "Mỗi sản phẩm chỉ được tải lên 1 ảnh."), fixture.attributes.get("validationErrors"));
    }

    @Test
    void removeImageCheckboxPassesASingleBooleanCommand() throws Exception {
        Fixture fixture = new Fixture();
        fixture.parameters.remove("inline");
        fixture.parameters.put("removeImage", "true");

        fixture.servlet.doPost(fixture.request, fixture.response);

        assertTrue(fixture.removeImage);
        assertNull(fixture.upload);
    }

    @Test
    void inlineUpdateDoesNotChangeImage() throws Exception {
        Fixture fixture = new Fixture();
        fixture.parameters.put("removeImage", "true");
        fixture.parts = List.of(imagePart("ignored.png"));

        fixture.servlet.doPost(fixture.request, fixture.response);

        assertFalse(fixture.removeImage);
        assertNull(fixture.upload);
    }

    private static Part imagePart(String filename) {
        byte[] content = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
        return proxy(Part.class, (p, method, args) -> switch (method.getName()) {
            case "getName" -> "image";
            case "getSubmittedFileName" -> filename;
            case "getContentType" -> "image/png";
            case "getSize" -> (long) content.length;
            case "getInputStream" -> new ByteArrayInputStream(content);
            default -> null;
        });
    }

    private static class Fixture {
        private final Map<String, Object> attributes = new HashMap<>();
        private final Map<String, String> parameters = new HashMap<>(Map.of("id", "5", "inline", "true"));
        private final Map<String, Object> sessionValues = new HashMap<>();
        private ProductMutationResult result = ProductMutationResult.success(5);
        private final ProductServlet servlet = new ProductServlet();
        private final HttpServletRequest request;
        private final HttpServletResponse response;
        private int statusCode;
        private String forwardedPath;
        private String redirectedPath;
        private List<Part> parts = List.of();
        private ProductImageUpload upload;
        private boolean removeImage;
        private boolean updateCalled;

        Fixture() throws Exception {
            sessionValues.put(SessionKeys.AUTHENTICATED_USER, new AuthenticatedUser(17, "admin@example.test", "Admin", UserRole.ADMIN));
            ProductService service = new ProductService(null, null, null, null, null) {
                @Override
                public ProductMutationResult update(AuthenticatedUser actor, long id, String categoryId, String sku,
                        String name, String description, String price, String stock, String status, boolean featured,
                        boolean removeImage, ProductImageUpload upload) {
                    Fixture.this.upload = upload;
                    Fixture.this.removeImage = removeImage;
                    updateCalled = true;
                    return result;
                }

                @Override
                public Optional<Product> findProduct(AuthenticatedUser actor, long productId) {
                    return Optional.empty();
                }

                @Override
                public List<Product> getProducts(AuthenticatedUser actor) { return List.of(); }

                @Override
                public List<Category> getCategories() { return List.of(new Category(1, "Danh mục", "category")); }

                @Override
                public Map<Long, List<ProductAuditLog>> getAuditLogsByProduct(AuthenticatedUser actor, List<Product> products) {
                    return Map.of();
                }
            };
            ServletContext context = proxy(ServletContext.class, (p, method, args) ->
                    method.getName().equals("getAttribute") && ApplicationContextKeys.PRODUCT_SERVICE.equals(args[0]) ? service : null);
            servlet.init(proxy(ServletConfig.class, (p, method, args) -> method.getName().equals("getServletContext") ? context : null));
            HttpSession session = proxy(HttpSession.class, (p, method, args) -> switch (method.getName()) {
                case "getAttribute" -> sessionValues.get(args[0]);
                case "setAttribute" -> sessionValues.put((String) args[0], args[1]);
                default -> null;
            });
            request = proxy(HttpServletRequest.class, (p, method, args) -> switch (method.getName()) {
                case "getServletPath" -> "/admin/products/edit";
                case "getMethod" -> "POST";
                case "getContextPath" -> "/store";
                case "getSession" -> session;
                case "getParameter" -> parameters.get(args[0]);
                case "getParts" -> parts;
                case "getAttribute" -> attributes.get(args[0]);
                case "setAttribute" -> attributes.put((String) args[0], args[1]);
                case "getRequestDispatcher" -> {
                    forwardedPath = (String) args[0];
                    yield proxy(RequestDispatcher.class, (dispatcher, operation, values) -> null);
                }
                default -> null;
            });
            response = proxy(HttpServletResponse.class, (p, method, args) -> {
                if (method.getName().equals("setStatus") || method.getName().equals("sendError")) statusCode = (Integer) args[0];
                if (method.getName().equals("sendRedirect")) redirectedPath = (String) args[0];
                return null;
            });
        }
    }

    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }
}
