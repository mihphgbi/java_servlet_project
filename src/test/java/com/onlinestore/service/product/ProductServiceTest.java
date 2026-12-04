package com.onlinestore.service.product;

import com.onlinestore.exception.DataAccessException;
import com.onlinestore.model.AuthenticatedUser;
import com.onlinestore.model.Category;
import com.onlinestore.model.Product;
import com.onlinestore.model.ProductAuditAction;
import com.onlinestore.model.ProductAuditLog;
import com.onlinestore.model.ProductImage;
import com.onlinestore.model.ProductImageUpload;
import com.onlinestore.model.ProductStatus;
import com.onlinestore.model.UserRole;
import com.onlinestore.service.product.ProductService.ProductMutationResult;
import com.onlinestore.service.product.ProductService.ProductMutationStatus;
import com.onlinestore.service.support.StubProductDao;
import com.onlinestore.service.transaction.TransactionCallback;
import com.onlinestore.service.transaction.TransactionManager;
import com.onlinestore.dao.ProductImageDao;
import com.onlinestore.service.product.storage.ProductImageStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProductServiceTest {
    private static final AuthenticatedUser ADMIN = new AuthenticatedUser(
            17,
            "admin@serein.test",
            "Serein Admin",
            UserRole.ADMIN
    );
    private static final AuthenticatedUser AGENT = new AuthenticatedUser(
            22,
            "agent@serein.test",
            "Serein Agent",
            UserRole.AGENT
    );

    @Test
    void capsRequestedLimitAtFifty() {
        CapturingProductDao productDao = new CapturingProductDao();
        ProductService service = service(productDao, new CapturingProductAuditLogDao());

        service.getLatestProducts(500);

        assertEquals(50, productDao.capturedLimit);
    }

    @Test
    void raisesNonPositiveLimitToOne() {
        CapturingProductDao productDao = new CapturingProductDao();
        ProductService service = service(productDao, new CapturingProductAuditLogDao());

        service.getLatestProducts(0);

        assertEquals(1, productDao.capturedLimit);
    }

    @Test
    void capsLandingProductsAtTwelve() {
        CapturingProductDao productDao = new CapturingProductDao();
        ProductService service = service(productDao, new CapturingProductAuditLogDao());

        service.getLandingProducts(100);

        assertEquals(12, productDao.capturedLandingLimit);
    }

    @Test
    void createsProductWithCreatorId() {
        CapturingProductDao productDao = new CapturingProductDao();
        CapturingProductAuditLogDao auditLogDao = new CapturingProductAuditLogDao();
        ProductService service = new ProductService(
                productDao,
                new CapturingProductImageDao(),
                auditLogDao,
                directTransaction(),
                new CapturingProductImageStorage()
        );

        ProductMutationResult result = service.create(
                ADMIN,
                "1",
                "TOY-001",
                "Doll Mùa Hè",
                "Doll cho góc sưu tầm",
                "250000",
                "5",
                "ACTIVE",
                true,
                null
        );

        assertEquals(ProductMutationStatus.SUCCESS, result.status());
        assertNotNull(productDao.createdProduct);
        assertEquals(17L, productDao.createdProduct.getCreatedBy());
        assertEquals("doll-mua-he-toy-001", productDao.createdProduct.getSlug());
        assertNotNull(auditLogDao.createdAuditLog);
        assertEquals(ProductAuditAction.CREATE, auditLogDao.createdAuditLog.getAction());
        assertEquals(ADMIN.getId(), auditLogDao.createdAuditLog.getChangedBy());
    }

    @Test
    void filtersManagementListByActorRole() {
        CapturingProductDao productDao = new CapturingProductDao();
        ProductService service = service(productDao, new CapturingProductAuditLogDao());

        service.getProducts(ADMIN);
        assertTrue(productDao.allProductsRequested);

        service.getProducts(AGENT);
        assertEquals(AGENT.getId(), productDao.requestedCreatorId);
    }

    @Test
    void systemProductIsManagedByAdminAndRetainsSystemCreatorAfterUpdate() {
        CapturingProductDao productDao = new CapturingProductDao();
        productDao.product = product(5, null);
        CapturingProductAuditLogDao auditLogDao = new CapturingProductAuditLogDao();
        ProductService service = service(productDao, auditLogDao);

        assertEquals("System", service.getProducts(ADMIN).get(0).getCreatorName());
        assertTrue(service.getProducts(AGENT).isEmpty());
        assertTrue(service.findProduct(AGENT, 5).isEmpty());
        assertEquals(ProductMutationStatus.NOT_FOUND, service.update(
                AGENT, 5, "1", "TOY-005", "Doll", "", "100", "2", "ACTIVE", false, false, null
        ).status());
        assertFalse(productDao.updateCalled);

        assertEquals(ProductMutationStatus.SUCCESS, service.update(
                ADMIN, 5, "1", "TOY-005", "Doll đã sửa", "", "100", "2", "ACTIVE", false, false, null
        ).status());
        assertNull(productDao.product.getCreatedBy());
        assertEquals("System", productDao.product.getCreatorName());
        assertEquals(ADMIN.getId(), auditLogDao.createdAuditLog.getChangedBy());
        assertEquals(ProductAuditAction.UPDATE, auditLogDao.createdAuditLog.getAction());
    }

    @Test
    void agentCannotLoadOrUpdateProductCreatedByAnotherAccount() {
        CapturingProductDao productDao = new CapturingProductDao();
        productDao.product = product(5, 99L);
        ProductService service = service(productDao, new CapturingProductAuditLogDao());

        assertTrue(service.findProduct(AGENT, 5).isEmpty());
        ProductMutationResult result = service.update(
                AGENT, 5, "1", "TOY-005", "Doll", "", "100", "2", "ACTIVE", false,
                false, null
        );

        assertEquals(ProductMutationStatus.NOT_FOUND, result.status());
        assertFalse(productDao.updateCalled);
        assertEquals(AGENT.getId(), productDao.requestedCreatorId);
    }

    @Test
    void adminCanUpdateAnyProductAndWritesAuditLog() {
        CapturingProductDao productDao = new CapturingProductDao();
        productDao.product = product(5, AGENT.getId());
        CapturingProductAuditLogDao auditLogDao = new CapturingProductAuditLogDao();
        ProductService service = service(productDao, auditLogDao);

        ProductMutationResult result = service.update(
                ADMIN, 5, "1", "TOY-005", "Doll đã sửa", "", "100", "2", "ACTIVE", false,
                false, null
        );

        assertEquals(ProductMutationStatus.SUCCESS, result.status());
        assertTrue(productDao.updateCalled);
        assertEquals(ProductAuditAction.UPDATE, auditLogDao.createdAuditLog.getAction());
        assertEquals(ADMIN.getId(), auditLogDao.createdAuditLog.getChangedBy());
    }

    @Test
    void agentCanUpdateOwnProductAndWritesAuditLog() {
        CapturingProductDao productDao = new CapturingProductDao();
        productDao.product = product(5, AGENT.getId());
        CapturingProductAuditLogDao auditLogDao = new CapturingProductAuditLogDao();
        ProductService service = service(productDao, auditLogDao);

        ProductMutationResult result = service.update(
                AGENT, 5, "1", "TOY-005", "Doll của agent", "", "100", "2", "ACTIVE", false,
                false, null
        );

        assertEquals(ProductMutationStatus.SUCCESS, result.status());
        assertTrue(productDao.updateCalled);
        assertEquals(AGENT.getId(), productDao.requestedCreatorId);
        assertEquals(ProductAuditAction.UPDATE, auditLogDao.createdAuditLog.getAction());
        assertEquals(AGENT.getId(), auditLogDao.createdAuditLog.getChangedBy());
    }

    @Test
    void agentCannotArchiveProductCreatedByAnotherAccount() {
        CapturingProductDao productDao = new CapturingProductDao();
        productDao.product = product(5, 99L);
        ProductService service = service(productDao, new CapturingProductAuditLogDao());

        ProductMutationResult result = service.archive(AGENT, 5);

        assertEquals(ProductMutationStatus.NOT_FOUND, result.status());
        assertFalse(productDao.archiveCalled);
    }

    @ParameterizedTest
    @EnumSource(value = ProductStatus.class, names = {"ACTIVE", "DRAFT", "INACTIVE"})
    void adminCanDeleteAnyProductAndWritesAuditLog(ProductStatus status) {
        CapturingProductDao productDao = new CapturingProductDao();
        productDao.product = product(5, AGENT.getId(), status);
        CapturingProductAuditLogDao auditLogDao = new CapturingProductAuditLogDao();
        ProductService service = service(productDao, auditLogDao);

        ProductMutationResult result = service.delete(ADMIN, 5);

        assertEquals(ProductMutationStatus.SUCCESS, result.status());
        assertEquals(5L, result.productId());
        assertTrue(productDao.deleteCalled);
        assertEquals(5L, auditLogDao.createdAuditLog.getProductId());
        assertEquals(ProductAuditAction.DELETE, auditLogDao.createdAuditLog.getAction());
        assertEquals(ADMIN.getId(), auditLogDao.createdAuditLog.getChangedBy());
    }

    @Test
    void agentCanDeleteOwnProduct() {
        CapturingProductDao productDao = new CapturingProductDao();
        productDao.product = product(5, AGENT.getId());
        CapturingProductAuditLogDao auditLogDao = new CapturingProductAuditLogDao();

        ProductMutationResult result = service(productDao, auditLogDao).delete(AGENT, 5);

        assertEquals(ProductMutationStatus.SUCCESS, result.status());
        assertTrue(productDao.deleteCalled);
        assertEquals(AGENT.getId(), productDao.requestedCreatorId);
        assertEquals(AGENT.getId(), auditLogDao.createdAuditLog.getChangedBy());
    }

    @Test
    void agentCannotDeleteAnotherAccountsProduct() {
        CapturingProductDao productDao = new CapturingProductDao();
        productDao.product = product(5, 99L);
        CapturingProductAuditLogDao auditLogDao = new CapturingProductAuditLogDao();

        ProductMutationResult result = service(productDao, auditLogDao).delete(AGENT, 5);

        assertEquals(ProductMutationStatus.NOT_FOUND, result.status());
        assertFalse(productDao.deleteCalled);
        assertTrue(auditLogDao.createdAuditLog == null);
    }

    @Test
    void deleteRejectsCustomerAndAnonymousActor() {
        CapturingProductDao productDao = new CapturingProductDao();
        ProductService service = service(productDao, new CapturingProductAuditLogDao());
        AuthenticatedUser customer = new AuthenticatedUser(30, "customer@serein.test", "Khách", UserRole.CUSTOMER);

        assertEquals(ProductMutationStatus.FORBIDDEN, service.delete(customer, 5).status());
        assertEquals(ProductMutationStatus.FORBIDDEN, service.delete(null, 5).status());
        assertFalse(productDao.deleteCalled);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void deleteRejectsInvalidProductId(long productId) {
        CapturingProductDao productDao = new CapturingProductDao();

        ProductMutationResult result = service(productDao, new CapturingProductAuditLogDao()).delete(ADMIN, productId);

        assertEquals(ProductMutationStatus.INVALID_INPUT, result.status());
        assertFalse(productDao.deleteCalled);
    }

    @Test
    void deleteReturnsNotFoundWithoutWritingAuditLog() {
        CapturingProductDao productDao = new CapturingProductDao();
        CapturingProductAuditLogDao auditLogDao = new CapturingProductAuditLogDao();

        ProductMutationResult result = service(productDao, auditLogDao).delete(ADMIN, 999);

        assertEquals(ProductMutationStatus.NOT_FOUND, result.status());
        assertFalse(productDao.deleteCalled);
        assertTrue(auditLogDao.createdAuditLog == null);
    }

    @Test
    void concurrentDeleteDoesNotWriteDuplicateAuditLog() {
        CapturingProductDao productDao = new CapturingProductDao();
        productDao.product = product(5, ADMIN.getId());
        productDao.deleteResult = false;
        CapturingProductAuditLogDao auditLogDao = new CapturingProductAuditLogDao();

        ProductMutationResult result = service(productDao, auditLogDao).delete(ADMIN, 5);

        assertEquals(ProductMutationStatus.NOT_FOUND, result.status());
        assertTrue(productDao.deleteCalled);
        assertTrue(auditLogDao.createdAuditLog == null);
    }

    @Test
    void deletedStatusCannotBeSubmittedThroughProductForm() {
        CapturingProductDao productDao = new CapturingProductDao();
        productDao.product = product(5, ADMIN.getId());
        ProductService service = service(productDao, new CapturingProductAuditLogDao());

        ProductMutationResult created = service.create(
                ADMIN, "1", "TOY-005", "Doll", "", "100", "2", "DELETED", false, null
        );
        ProductMutationResult updated = service.update(
                ADMIN, 5, "1", "TOY-005", "Doll", "", "100", "2", "DELETED", false,
                false, null
        );

        assertEquals(ProductMutationStatus.INVALID_INPUT, created.status());
        assertEquals(ProductMutationStatus.INVALID_INPUT, updated.status());
        assertTrue(created.validationErrors().containsKey("status"));
        assertTrue(updated.validationErrors().containsKey("status"));
        assertTrue(productDao.createdProduct == null);
        assertFalse(productDao.updateCalled);
    }

    @Test
    void onlyAdminCanReadAuditLogsGroupedByProduct() {
        CapturingProductAuditLogDao auditLogDao = new CapturingProductAuditLogDao();
        auditLogDao.latestAuditLogs = List.of(new ProductAuditLog(
                1, 5, "TOY-005", "Doll", ProductAuditAction.UPDATE,
                ADMIN.getId(), ADMIN.getFullName(), null
        ));
        ProductService service = service(new CapturingProductDao(), auditLogDao);
        List<Product> products = List.of(product(5, ADMIN.getId()));

        assertEquals(1, service.getAuditLogsByProduct(ADMIN, products).get(5L).size());
        assertTrue(service.getAuditLogsByProduct(AGENT, products).isEmpty());
        assertEquals(1, auditLogDao.findLatestCalls);
        assertEquals(List.of(5L), auditLogDao.requestedProductIds);
        assertEquals(100, auditLogDao.requestedLimitPerProduct);
    }

    @Test
    void rejectsCustomerEvenWhenControllerIsBypassed() {
        ProductService service = new ProductService(
                new CapturingProductDao(),
                new CapturingProductImageDao(),
                new CapturingProductAuditLogDao(),
                directTransaction(),
                new CapturingProductImageStorage()
        );
        AuthenticatedUser customer = new AuthenticatedUser(
                22,
                "customer@serein.test",
                "Customer",
                UserRole.CUSTOMER
        );

        ProductMutationResult result = service.create(
                customer, "1", "TOY-001", "Doll", "", "1", "1", "ACTIVE", false, null
        );

        assertEquals(ProductMutationStatus.FORBIDDEN, result.status());
    }

    @Test
    void validatesPriceStockAndCategory() {
        ProductService service = new ProductService(
                new CapturingProductDao(),
                new CapturingProductImageDao(),
                new CapturingProductAuditLogDao(),
                directTransaction(),
                new CapturingProductImageStorage()
        );

        ProductMutationResult result = service.create(
                ADMIN, "99", "", "", "", "-1", "-2", "UNKNOWN", false, null
        );

        assertEquals(ProductMutationStatus.INVALID_INPUT, result.status());
        assertEquals(6, result.validationErrors().size());
    }

    @Test
    void createsSingleUploadedImage() {
        CapturingProductImageDao imageDao = new CapturingProductImageDao();
        CapturingProductImageStorage storage = new CapturingProductImageStorage();
        ProductService service = new ProductService(
                new CapturingProductDao(), imageDao, new CapturingProductAuditLogDao(), directTransaction(), storage
        );

        ProductMutationResult result = service.create(
                ADMIN, "1", "TOY-IMG-1", "Doll", "", "100", "2", "ACTIVE", false,
                pngUpload("front.png")
        );

        assertEquals(ProductMutationStatus.SUCCESS, result.status());
        assertEquals(101L, imageDao.image.getProductId());
        assertEquals("front.png", imageDao.image.getOriginalFilename());
        assertEquals("image/png", imageDao.image.getContentType());
        assertEquals(1, imageDao.replaceCalls);
        assertEquals(1, storage.storeCalls);
    }

    @Test
    void newUploadReplacesCurrentImage() {
        CapturingProductDao productDao = new CapturingProductDao();
        productDao.product = product(5, ADMIN.getId());
        CapturingProductImageDao imageDao = new CapturingProductImageDao();
        imageDao.image = productImage(10, "old.png");
        CapturingProductImageStorage storage = new CapturingProductImageStorage();
        ProductService service = new ProductService(
                productDao, imageDao, new CapturingProductAuditLogDao(), directTransaction(), storage
        );

        ProductMutationResult result = service.update(
                ADMIN, 5, "1", "TOY-005", "Doll", "", "100", "2", "ACTIVE", false,
                false, pngUpload("replacement.png")
        );

        assertEquals(ProductMutationStatus.SUCCESS, result.status());
        assertEquals("replacement.png", imageDao.image.getOriginalFilename());
        assertEquals(List.of("old.png"), storage.deletedKeys);
        assertEquals(1, imageDao.replaceCalls);
    }

    @Test
    void updateWithoutUploadLeavesCurrentImageUntouched() {
        CapturingProductDao productDao = new CapturingProductDao();
        productDao.product = product(5, ADMIN.getId());
        CapturingProductImageDao imageDao = new CapturingProductImageDao();
        ProductImage original = productImage(10, "current.png");
        imageDao.image = original;
        CapturingProductImageStorage storage = new CapturingProductImageStorage();
        ProductService service = new ProductService(
                productDao, imageDao, new CapturingProductAuditLogDao(), directTransaction(), storage
        );

        ProductMutationResult result = service.update(
                ADMIN, 5, "1", "TOY-005", "Doll", "", "100", "2", "ACTIVE", false,
                false, null
        );

        assertEquals(ProductMutationStatus.SUCCESS, result.status());
        assertEquals(original, imageDao.image);
        assertEquals(0, imageDao.replaceCalls);
        assertEquals(0, imageDao.deleteCalls);
        assertEquals(0, storage.storeCalls);
        assertTrue(storage.deletedKeys.isEmpty());
    }

    @Test
    void removesCurrentImage() {
        CapturingProductDao productDao = new CapturingProductDao();
        productDao.product = product(5, ADMIN.getId());
        CapturingProductImageDao imageDao = new CapturingProductImageDao();
        imageDao.image = productImage(10, "current.png");
        CapturingProductImageStorage storage = new CapturingProductImageStorage();
        ProductService service = new ProductService(
                productDao, imageDao, new CapturingProductAuditLogDao(), directTransaction(), storage
        );

        ProductMutationResult result = service.update(
                ADMIN, 5, "1", "TOY-005", "Doll", "", "100", "2", "ACTIVE", false,
                true, null
        );

        assertEquals(ProductMutationStatus.SUCCESS, result.status());
        assertTrue(imageDao.findByProductId(5).isEmpty());
        assertEquals(1, imageDao.deleteCalls);
        assertEquals(List.of("current.png"), storage.deletedKeys);
        assertNull(productDao.product.getImageUrl());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void preservesOrRemovesLegacyImageAccordingToCommand(boolean removeImage) {
        CapturingProductDao productDao = new CapturingProductDao();
        productDao.product = product(5, ADMIN.getId(), ProductStatus.ACTIVE, "/legacy.png");
        ProductService service = service(productDao, new CapturingProductAuditLogDao());

        ProductMutationResult result = service.update(
                ADMIN, 5, "1", "TOY-005", "Doll", "", "100", "2", "ACTIVE", false,
                removeImage, null
        );

        assertEquals(ProductMutationStatus.SUCCESS, result.status());
        assertEquals(removeImage ? null : "/legacy.png", productDao.product.getImageUrl());
    }

    @Test
    void invalidReplacementLeavesCurrentImageUntouched() {
        CapturingProductDao productDao = new CapturingProductDao();
        productDao.product = product(5, ADMIN.getId());
        CapturingProductImageDao imageDao = new CapturingProductImageDao();
        imageDao.image = productImage(10, "current.png");
        CapturingProductImageStorage storage = new CapturingProductImageStorage();
        ProductService service = new ProductService(
                productDao, imageDao, new CapturingProductAuditLogDao(), directTransaction(), storage
        );

        ProductMutationResult result = service.update(
                ADMIN, 5, "1", "TOY-005", "Doll", "", "100", "2", "ACTIVE", false,
                true, new ProductImageUpload("fake.png", "image/png", "not an image".getBytes())
        );

        assertEquals(ProductMutationStatus.INVALID_INPUT, result.status());
        assertTrue(result.validationErrors().containsKey("image"));
        assertFalse(productDao.updateCalled);
        assertEquals("current.png", imageDao.image.getStorageKey());
        assertEquals(0, storage.storeCalls);
        assertTrue(storage.deletedKeys.isEmpty());
    }

    @Test
    void rejectsEmptyAndOversizedUploadsBeforeWritingStorage() {
        CapturingProductImageStorage storage = new CapturingProductImageStorage();
        ProductService service = new ProductService(
                new CapturingProductDao(), new CapturingProductImageDao(), new CapturingProductAuditLogDao(),
                directTransaction(), storage
        );

        for (byte[] content : List.of(new byte[0], new byte[ProductService.MAX_IMAGE_SIZE_BYTES + 1])) {
            ProductMutationResult result = service.create(
                    ADMIN, "1", "TOY-005", "Doll", "", "100", "2", "ACTIVE", false,
                    new ProductImageUpload("invalid.png", "image/png", content)
            );
            assertEquals(ProductMutationStatus.INVALID_INPUT, result.status());
            assertTrue(result.validationErrors().containsKey("image"));
        }
        assertEquals(0, storage.storeCalls);
    }

    @Test
    void transactionFailureCleansNewFileAndKeepsCurrentFile() {
        CapturingProductDao productDao = new CapturingProductDao() {
            @Override
            public boolean update(Connection connection, Product product) {
                throw new DataAccessException("Simulated update failure");
            }
        };
        productDao.product = product(5, ADMIN.getId());
        CapturingProductImageDao imageDao = new CapturingProductImageDao();
        imageDao.image = productImage(10, "current.png");
        CapturingProductImageStorage storage = new CapturingProductImageStorage();
        ProductService service = new ProductService(
                productDao, imageDao, new CapturingProductAuditLogDao(), directTransaction(), storage
        );

        assertThrows(DataAccessException.class, () -> service.update(
                ADMIN, 5, "1", "TOY-005", "Doll", "", "100", "2", "ACTIVE", false,
                false, pngUpload("replacement.png")
        ));

        assertEquals("current.png", imageDao.image.getStorageKey());
        assertEquals(List.of("image-1.png"), storage.deletedKeys);
    }

    private static ProductImageUpload pngUpload(String filename) {
        return new ProductImageUpload(
                filename,
                "image/png",
                new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a}
        );
    }

    private static ProductImage productImage(long id, String storageKey) {
        return new ProductImage(
                id, 5, storageKey, "/product-images/" + storageKey, storageKey,
                "image/png", 8, null
        );
    }

    private TransactionManager directTransaction() {
        return new TransactionManager() {
            @Override
            public <T> T execute(TransactionCallback<T> callback) {
                return callback.execute((Connection) null);
            }
        };
    }

    private ProductService service(
            CapturingProductDao productDao,
            CapturingProductAuditLogDao auditLogDao
    ) {
        return new ProductService(
                productDao,
                new CapturingProductImageDao(),
                auditLogDao,
                directTransaction(),
                new CapturingProductImageStorage()
        );
    }

    private static Product product(long id, Long createdBy) {
        return product(id, createdBy, ProductStatus.ACTIVE);
    }

    private static Product product(long id, Long createdBy, ProductStatus status) {
        return product(id, createdBy, status, null);
    }

    private static Product product(long id, Long createdBy, ProductStatus status, String imageUrl) {
        return new Product(
                id,
                1,
                "TOY-005",
                "Doll",
                "doll-toy-005",
                null,
                new BigDecimal("100.00"),
                2,
                imageUrl,
                status,
                false,
                createdBy,
                "Creator",
                "Doll & Đồ chơi",
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    private static class CapturingProductDao extends StubProductDao {
        private Product createdProduct;
        private Product product;
        private boolean allProductsRequested;
        private long requestedCreatorId;
        private boolean updateCalled;
        private boolean archiveCalled;
        private boolean deleteCalled;
        private boolean deleteResult = true;

        private int capturedLimit;
        private int capturedLandingLimit;

        @Override
        public List<Product> findLatestActive(int limit) {
            capturedLimit = limit;
            return List.of();
        }

        @Override
        public List<Product> findLandingProducts(int limit) {
            capturedLandingLimit = limit;
            return List.of();
        }

        @Override
        public List<Product> findAllForManagement() {
            allProductsRequested = true;
            return product == null ? List.of() : List.of(product);
        }

        @Override
        public List<Product> findAllForManagementByCreator(long creatorId) {
            requestedCreatorId = creatorId;
            return product != null && Long.valueOf(creatorId).equals(product.getCreatedBy())
                    ? List.of(product)
                    : List.of();
        }

        @Override
        public Optional<Product> findById(long id) {
            return product != null && product.getId() == id ? Optional.of(product) : Optional.empty();
        }

        @Override
        public Optional<Product> findByIdAndCreator(long id, long creatorId) {
            requestedCreatorId = creatorId;
            return product != null
                    && product.getId() == id
                    && Long.valueOf(creatorId).equals(product.getCreatedBy())
                    ? Optional.of(product)
                    : Optional.empty();
        }

        @Override
        public List<Category> findActiveCategories() {
            return List.of(new Category(1, "Doll & Đồ chơi", "do-choi"));
        }

        @Override
        public long create(Connection connection, Product product) {
            createdProduct = product;
            return 101;
        }

        @Override
        public boolean update(Connection connection, Product product) {
            updateCalled = true;
            this.product = product;
            return true;
        }

        @Override
        public boolean archive(Connection connection, long productId) {
            archiveCalled = true;
            return true;
        }

        @Override
        public boolean delete(Connection connection, long productId) {
            deleteCalled = true;
            return deleteResult;
        }
    }

    private static class CapturingProductImageDao implements ProductImageDao {
        private ProductImage image;
        private int replaceCalls;
        private int deleteCalls;

        @Override
        public Optional<ProductImage> findByProductId(long productId) {
            return Optional.ofNullable(image);
        }

        @Override
        public void replace(Connection connection, ProductImage image) {
            replaceCalls++;
            this.image = image;
        }

        @Override
        public void delete(Connection connection, long productId) {
            deleteCalls++;
            image = null;
        }
    }

    private static class CapturingProductImageStorage implements ProductImageStorage {
        private int storeCalls;
        private final List<String> deletedKeys = new java.util.ArrayList<>();

        @Override
        public StoredProductImage store(ProductImageUpload upload, String detectedContentType) {
            storeCalls++;
            String key = "image-" + storeCalls + ".png";
            return new StoredProductImage(key, "/product-images/" + key);
        }

        @Override
        public void delete(String storageKey) {
            deletedKeys.add(storageKey);
        }

        @Override
        public Optional<StoredImageContent> open(String storageKey) {
            return Optional.empty();
        }
    }

    private static class CapturingProductAuditLogDao extends StubProductAuditLogDao {
        private ProductAuditLog createdAuditLog;
        private List<ProductAuditLog> latestAuditLogs = List.of();
        private int findLatestCalls;
        private List<Long> requestedProductIds = List.of();
        private int requestedLimitPerProduct;

        @Override
        public void create(Connection connection, ProductAuditLog auditLog) {
            createdAuditLog = auditLog;
        }

        @Override
        public List<ProductAuditLog> findLatestByProductIds(List<Long> productIds, int limitPerProduct) {
            findLatestCalls++;
            requestedProductIds = List.copyOf(productIds);
            requestedLimitPerProduct = limitPerProduct;
            return latestAuditLogs;
        }
    }
}
