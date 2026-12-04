package com.onlinestore.service.product;

import com.onlinestore.dao.ProductAuditLogDao;
import com.onlinestore.dao.ProductDao;
import com.onlinestore.dao.ProductImageDao;
import com.onlinestore.exception.DuplicateProductException;
import com.onlinestore.exception.ProductImageStorageException;
import com.onlinestore.model.AuthenticatedUser;
import com.onlinestore.model.Category;
import com.onlinestore.model.Product;
import com.onlinestore.model.ProductAuditAction;
import com.onlinestore.model.ProductAuditLog;
import com.onlinestore.model.ProductImage;
import com.onlinestore.model.ProductImageUpload;
import com.onlinestore.model.ProductStatus;
import com.onlinestore.model.UserRole;
import com.onlinestore.service.transaction.TransactionManager;
import com.onlinestore.service.product.storage.ProductImageStorage;
import com.onlinestore.service.product.storage.ProductImageStorage.StoredProductImage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class ProductService {
    private static final Logger LOGGER = LoggerFactory.getLogger(ProductService.class);
    private static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_LANDING_PRODUCTS = 12;
    private static final int MAX_AUDIT_LOGS_PER_PRODUCT = 100;
    private static final int MAX_SKU_LENGTH = 64;
    private static final int MAX_NAME_LENGTH = 200;
    private static final int MAX_DESCRIPTION_LENGTH = 10_000;
    public static final int MAX_IMAGE_SIZE_BYTES = 5 * 1024 * 1024;
    private static final BigDecimal MAX_PRICE = new BigDecimal("9999999999999.99");
    private static final Pattern SKU_PATTERN = Pattern.compile("^[A-Z0-9][A-Z0-9._-]*$");
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private final ProductDao productDao;
    private final ProductImageDao productImageDao;
    private final ProductAuditLogDao productAuditLogDao;
    private final TransactionManager transactionManager;
    private final ProductImageStorage productImageStorage;

    public ProductService(
            ProductDao productDao,
            ProductImageDao productImageDao,
            ProductAuditLogDao productAuditLogDao,
            TransactionManager transactionManager,
            ProductImageStorage productImageStorage
    ) {
        this.productDao = productDao;
        this.productImageDao = productImageDao;
        this.productAuditLogDao = productAuditLogDao;
        this.transactionManager = transactionManager;
        this.productImageStorage = productImageStorage;
    }

    public List<Product> getLatestProducts(int requestedLimit) {
        int safeLimit = Math.max(1, Math.min(requestedLimit, MAX_PAGE_SIZE));
        return productDao.findLatestActive(safeLimit);
    }

    public List<Product> getLandingProducts(int requestedLimit) {
        int safeLimit = Math.max(1, Math.min(requestedLimit, MAX_LANDING_PRODUCTS));
        return productDao.findLandingProducts(safeLimit);
    }

    public List<Product> getProducts(AuthenticatedUser actor) {
        if (actor == null) {
            return List.of();
        }
        if (actor.getRole() == UserRole.ADMIN) {
            return productDao.findAllForManagement();
        }
        if (actor.getRole() == UserRole.AGENT) {
            return productDao.findAllForManagementByCreator(actor.getId());
        }
        return List.of();
    }

    public Map<Long, List<ProductAuditLog>> getAuditLogsByProduct(
            AuthenticatedUser actor,
            List<Product> products
    ) {
        if (actor == null || actor.getRole() != UserRole.ADMIN || products == null || products.isEmpty()) {
            return Map.of();
        }

        List<Long> productIds = products.stream()
                .map(Product::getId)
                .filter(productId -> productId > 0)
                .distinct()
                .toList();
        if (productIds.isEmpty()) {
            return Map.of();
        }

        return productAuditLogDao.findLatestByProductIds(productIds, MAX_AUDIT_LOGS_PER_PRODUCT)
                .stream()
                .collect(Collectors.groupingBy(
                        ProductAuditLog::getProductId,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));
    }

    public List<Category> getCategories() {
        return productDao.findActiveCategories();
    }

    public Optional<Product> findProduct(AuthenticatedUser actor, long productId) {
        if (actor == null) {
            return Optional.empty();
        }
        if (actor.getRole() == UserRole.ADMIN) {
            return productDao.findById(productId);
        }
        if (actor.getRole() == UserRole.AGENT) {
            return productDao.findByIdAndCreator(productId, actor.getId());
        }
        return Optional.empty();
    }

    public ProductMutationResult create(
            AuthenticatedUser actor,
            String rawCategoryId,
            String rawSku,
            String rawName,
            String rawDescription,
            String rawPrice,
            String rawStockQuantity,
            String rawStatus,
            boolean featured,
            ProductImageUpload upload
    ) {
        if (!canManage(actor)) {
            return ProductMutationResult.forbidden();
        }
        ValidatedProduct validated = validateProduct(
                rawCategoryId,
                rawSku,
                rawName,
                rawDescription,
                rawPrice,
                rawStockQuantity,
                rawStatus
        );
        Map<String, String> errors = validated.errors();
        String contentType = upload == null ? null : validateUpload(upload, errors);
        if (!errors.isEmpty()) {
            return ProductMutationResult.invalid(errors);
        }

        Product product = toProduct(0, validated, featured, actor.getId(), null, null);
        StoredProductImage storedImage;
        try {
            storedImage = upload == null ? null : productImageStorage.store(upload, contentType);
        } catch (ProductImageStorageException exception) {
            LOGGER.error("Không thể lưu file ảnh khi tạo sản phẩm.", exception);
            return ProductMutationResult.uploadFailed();
        }
        try {
            long productId = transactionManager.execute(connection -> {
                long createdProductId = productDao.create(connection, product);
                if (storedImage != null) {
                    productImageDao.replace(connection, toImage(createdProductId, upload, contentType, storedImage));
                }
                createAuditLog(
                        connection,
                        createdProductId,
                        product,
                        ProductAuditAction.CREATE,
                        actor
                );
                return createdProductId;
            });
            return ProductMutationResult.success(productId);
        } catch (DuplicateProductException exception) {
            cleanupStoredImage(storedImage);
            LOGGER.warn("Không thể tạo sản phẩm vì SKU hoặc đường dẫn đã tồn tại.", exception);
            return ProductMutationResult.duplicate();
        } catch (RuntimeException exception) {
            cleanupStoredImage(storedImage);
            throw exception;
        }
    }

    public ProductMutationResult update(
            AuthenticatedUser actor,
            long productId,
            String rawCategoryId,
            String rawSku,
            String rawName,
            String rawDescription,
            String rawPrice,
            String rawStockQuantity,
            String rawStatus,
            boolean featured,
            boolean removeImage,
            ProductImageUpload upload
    ) {
        if (!canManage(actor)) {
            return ProductMutationResult.forbidden();
        }
        Optional<Product> existing = findProduct(actor, productId);
        if (existing.isEmpty()) {
            return ProductMutationResult.notFound();
        }
        ValidatedProduct validated = validateProduct(
                rawCategoryId,
                rawSku,
                rawName,
                rawDescription,
                rawPrice,
                rawStockQuantity,
                rawStatus
        );
        Map<String, String> errors = validated.errors();
        String contentType = upload == null ? null : validateUpload(upload, errors);
        if (!errors.isEmpty()) {
            return ProductMutationResult.invalid(errors);
        }

        Optional<ProductImage> existingImage = productImageDao.findByProductId(productId);
        boolean imageChanged = upload != null || removeImage;
        String legacyImageUrl = imageChanged || existingImage.isPresent() ? null : existing.get().getImageUrl();
        Product product = toProduct(
                productId,
                validated,
                featured,
                existing.get().getCreatedBy(),
                existing.get().getCreatorName(),
                legacyImageUrl
        );
        StoredProductImage storedImage;
        try {
            storedImage = upload == null ? null : productImageStorage.store(upload, contentType);
        } catch (ProductImageStorageException exception) {
            LOGGER.error("Không thể lưu file ảnh khi cập nhật sản phẩm {}.", productId, exception);
            return ProductMutationResult.uploadFailed();
        }
        try {
            boolean updated = transactionManager.execute(connection -> {
                boolean productUpdated = productDao.update(connection, product);
                if (productUpdated) {
                    if (storedImage != null) {
                        productImageDao.replace(connection, toImage(productId, upload, contentType, storedImage));
                    } else if (removeImage) {
                        productImageDao.delete(connection, productId);
                    }
                    createAuditLog(connection, productId, product, ProductAuditAction.UPDATE, actor);
                }
                return productUpdated;
            });
            if (updated) {
                if (imageChanged) {
                    existingImage.ifPresent(image -> deleteStoredImageQuietly(image.getStorageKey()));
                }
            } else {
                cleanupStoredImage(storedImage);
            }
            return updated ? ProductMutationResult.success(productId) : ProductMutationResult.notFound();
        } catch (DuplicateProductException exception) {
            cleanupStoredImage(storedImage);
            LOGGER.warn("Không thể cập nhật sản phẩm vì SKU hoặc đường dẫn đã tồn tại.", exception);
            return ProductMutationResult.duplicate();
        } catch (RuntimeException exception) {
            cleanupStoredImage(storedImage);
            throw exception;
        }
    }

    public ProductMutationResult archive(AuthenticatedUser actor, long productId) {
        if (!canManage(actor)) {
            return ProductMutationResult.forbidden();
        }
        Optional<Product> existing = findProduct(actor, productId);
        if (existing.isEmpty()) {
            return ProductMutationResult.notFound();
        }
        boolean archived = transactionManager.execute(connection -> {
            boolean productArchived = productDao.archive(connection, productId);
            if (productArchived) {
                createAuditLog(
                        connection,
                        productId,
                        existing.get(),
                        ProductAuditAction.ARCHIVE,
                        actor
                );
            }
            return productArchived;
        });
        return archived ? ProductMutationResult.success(productId) : ProductMutationResult.notFound();
    }

    public ProductMutationResult delete(AuthenticatedUser actor, long productId) {
        if (!canManage(actor)) {
            return ProductMutationResult.forbidden();
        }
        if (productId <= 0) {
            return ProductMutationResult.invalid(Map.of("id", "Mã sản phẩm không hợp lệ."));
        }
        Optional<Product> existing = findProduct(actor, productId);
        if (existing.isEmpty()) {
            return ProductMutationResult.notFound();
        }
        boolean deleted = transactionManager.execute(connection -> {
            boolean productDeleted = productDao.delete(connection, productId);
            if (productDeleted) {
                createAuditLog(connection, productId, existing.get(), ProductAuditAction.DELETE, actor);
            }
            return productDeleted;
        });
        return deleted ? ProductMutationResult.success(productId) : ProductMutationResult.notFound();
    }

    private void createAuditLog(
            Connection connection,
            long productId,
            Product product,
            ProductAuditAction action,
            AuthenticatedUser actor
    ) {
        productAuditLogDao.create(connection, new ProductAuditLog(
                0,
                productId,
                product.getSku(),
                product.getName(),
                action,
                actor.getId(),
                actor.getFullName(),
                null
        ));
    }

    private Product toProduct(
            long id,
            ValidatedProduct validated,
            boolean featured,
            Long createdBy,
            String creatorName,
            String legacyImageUrl
    ) {
        return new Product(
                id,
                validated.categoryId(),
                validated.sku(),
                validated.name(),
                createSlug(validated.name(), validated.sku()),
                validated.description(),
                validated.price(),
                validated.stockQuantity(),
                legacyImageUrl,
                validated.status(),
                featured,
                createdBy,
                creatorName,
                null,
                null,
                null
        );
    }

    private boolean canManage(AuthenticatedUser actor) {
        return actor != null && (actor.getRole() == UserRole.ADMIN || actor.getRole() == UserRole.AGENT);
    }

    private String createSlug(String name, String sku) {
        String normalizedName = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        String normalizedSku = sku.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        int maxNameLength = Math.max(1, 219 - normalizedSku.length());
        if (normalizedName.length() > maxNameLength) {
            normalizedName = normalizedName.substring(0, maxNameLength).replaceAll("-+$", "");
        }
        return normalizedName + "-" + normalizedSku;
    }

    private ValidatedProduct validateProduct(
            String rawCategoryId,
            String rawSku,
            String rawName,
            String rawDescription,
            String rawPrice,
            String rawStockQuantity,
            String rawStatus
    ) {
        Map<String, String> errors = new LinkedHashMap<>();
        Long categoryId = parsePositiveLong(rawCategoryId);
        String sku = normalize(rawSku).toUpperCase(Locale.ROOT);
        String name = normalize(rawName);
        String description = normalizeOptional(rawDescription);
        BigDecimal price = parsePrice(rawPrice);
        Integer stockQuantity = parseStock(rawStockQuantity);
        ProductStatus status = parseStatus(rawStatus);

        if (categoryId == null || productDao.findActiveCategories().stream()
                .noneMatch(category -> category.id() == categoryId)) {
            errors.put("categoryId", "Vui lòng chọn danh mục đang hoạt động.");
        }
        if (sku.isBlank()) {
            errors.put("sku", "Vui lòng nhập SKU.");
        } else if (sku.length() > MAX_SKU_LENGTH || !SKU_PATTERN.matcher(sku).matches()) {
            errors.put("sku", "SKU tối đa 64 ký tự, chỉ gồm chữ, số, dấu chấm, gạch ngang hoặc gạch dưới.");
        }
        if (name.isBlank()) {
            errors.put("name", "Vui lòng nhập tên sản phẩm.");
        } else if (name.length() > MAX_NAME_LENGTH) {
            errors.put("name", "Tên sản phẩm không được vượt quá 200 ký tự.");
        }
        if (description != null && description.length() > MAX_DESCRIPTION_LENGTH) {
            errors.put("description", "Mô tả không được vượt quá 10.000 ký tự.");
        }
        if (price == null || price.signum() < 0 || price.compareTo(MAX_PRICE) > 0) {
            errors.put("price", "Giá phải là số từ 0 đến 9.999.999.999.999,99.");
        }
        if (stockQuantity == null || stockQuantity < 0) {
            errors.put("stockQuantity", "Tồn kho phải là số nguyên không âm.");
        }
        if (status == null || status == ProductStatus.DELETED) {
            errors.put("status", "Vui lòng chọn trạng thái hợp lệ.");
        }

        return new ValidatedProduct(
                errors,
                categoryId == null ? 0 : categoryId,
                sku,
                name,
                description,
                price,
                stockQuantity == null ? 0 : stockQuantity,
                status == null ? ProductStatus.DRAFT : status
        );
    }

    private String validateUpload(ProductImageUpload upload, Map<String, String> errors) {
        if (upload.size() == 0) {
            errors.putIfAbsent("image", "Tệp ảnh không được để trống.");
            return null;
        }
        if (upload.size() > MAX_IMAGE_SIZE_BYTES) {
            errors.putIfAbsent("image", "Mỗi ảnh không được vượt quá 5 MB.");
            return null;
        }

        String normalizedFilename = sanitizeFilename(upload.originalFilename());
        if (normalizedFilename.isBlank() || normalizedFilename.length() > 255) {
            errors.putIfAbsent("image", "Tên tệp ảnh không hợp lệ.");
            return null;
        }

        String declaredContentType = upload.contentType().toLowerCase(Locale.ROOT);
        String detectedContentType = detectImageContentType(upload.content());
        if (!ALLOWED_IMAGE_TYPES.contains(declaredContentType)
                || detectedContentType == null
                || !declaredContentType.equals(detectedContentType)) {
            errors.putIfAbsent("image", "Chỉ chấp nhận ảnh JPEG, PNG hoặc WebP hợp lệ.");
            return null;
        }
        return detectedContentType;
    }

    private String sanitizeFilename(String filename) {
        String normalized = filename == null ? "" : filename.replace('\\', '/');
        int lastSeparator = normalized.lastIndexOf('/');
        String basename = lastSeparator >= 0 ? normalized.substring(lastSeparator + 1) : normalized;
        return basename.replaceAll("[\\p{Cntrl}]", "").trim();
    }

    private String detectImageContentType(byte[] content) {
        if (content.length >= 3
                && (content[0] & 0xff) == 0xff
                && (content[1] & 0xff) == 0xd8
                && (content[2] & 0xff) == 0xff) {
            return "image/jpeg";
        }
        if (content.length >= 8
                && (content[0] & 0xff) == 0x89
                && content[1] == 0x50
                && content[2] == 0x4e
                && content[3] == 0x47
                && content[4] == 0x0d
                && content[5] == 0x0a
                && content[6] == 0x1a
                && content[7] == 0x0a) {
            return "image/png";
        }
        if (content.length >= 12
                && content[0] == 'R'
                && content[1] == 'I'
                && content[2] == 'F'
                && content[3] == 'F'
                && content[8] == 'W'
                && content[9] == 'E'
                && content[10] == 'B'
                && content[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    private ProductImage toImage(
            long productId,
            ProductImageUpload upload,
            String contentType,
            StoredProductImage storedImage
    ) {
        return new ProductImage(
                0, productId, storedImage.storageKey(), storedImage.imageUrl(),
                sanitizeFilename(upload.originalFilename()), contentType, upload.size(), null
        );
    }

    private void cleanupStoredImage(StoredProductImage storedImage) {
        if (storedImage != null) {
            deleteStoredImageQuietly(storedImage.storageKey());
        }
    }

    private void deleteStoredImageQuietly(String storageKey) {
        try {
            productImageStorage.delete(storageKey);
        } catch (ProductImageStorageException exception) {
            LOGGER.warn("Không thể dọn file ảnh sản phẩm không còn được sử dụng.", exception);
        }
    }

    private BigDecimal parsePrice(String rawValue) {
        try {
            return new BigDecimal(normalize(rawValue).replace(',', '.')).setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException | NumberFormatException exception) {
            return null;
        }
    }

    private Integer parseStock(String rawValue) {
        try {
            return Integer.valueOf(normalize(rawValue));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private Long parsePositiveLong(String rawValue) {
        try {
            long value = Long.parseLong(normalize(rawValue));
            return value > 0 ? value : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private ProductStatus parseStatus(String rawStatus) {
        try {
            return ProductStatus.valueOf(normalize(rawStatus).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ");
    }

    private String normalizeOptional(String value) {
        String normalized = normalize(value);
        return normalized.isEmpty() ? null : normalized;
    }

    private record ValidatedProduct(
            Map<String, String> errors,
            long categoryId,
            String sku,
            String name,
            String description,
            BigDecimal price,
            int stockQuantity,
            ProductStatus status
    ) {
    }

    public record ProductMutationResult(
            ProductMutationStatus status,
            Map<String, String> validationErrors,
            Long productId
    ) {
        public ProductMutationResult {
            validationErrors = Map.copyOf(validationErrors);
        }

        public static ProductMutationResult success(long productId) {
            return new ProductMutationResult(ProductMutationStatus.SUCCESS, Map.of(), productId);
        }

        public static ProductMutationResult invalid(Map<String, String> errors) {
            return new ProductMutationResult(ProductMutationStatus.INVALID_INPUT, errors, null);
        }

        public static ProductMutationResult forbidden() {
            return new ProductMutationResult(ProductMutationStatus.FORBIDDEN, Map.of(), null);
        }

        public static ProductMutationResult notFound() {
            return new ProductMutationResult(ProductMutationStatus.NOT_FOUND, Map.of(), null);
        }

        public static ProductMutationResult duplicate() {
            return new ProductMutationResult(
                    ProductMutationStatus.DUPLICATE,
                    Map.of("sku", "SKU đã tồn tại hoặc tạo ra đường dẫn trùng với sản phẩm khác."),
                    null
            );
        }

        public static ProductMutationResult uploadFailed() {
            return new ProductMutationResult(
                    ProductMutationStatus.UPLOAD_FAILED,
                    Map.of("image", "Không thể lưu ảnh lúc này. Vui lòng thử lại."),
                    null
            );
        }

        public boolean isSuccess() {
            return status == ProductMutationStatus.SUCCESS;
        }
    }

    public enum ProductMutationStatus {
        SUCCESS,
        INVALID_INPUT,
        FORBIDDEN,
        NOT_FOUND,
        DUPLICATE,
        UPLOAD_FAILED
    }
}
