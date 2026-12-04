package com.onlinestore.service.category;

import com.onlinestore.dao.CategoryDao;
import com.onlinestore.exception.DuplicateCategoryException;
import com.onlinestore.model.AuthenticatedUser;
import com.onlinestore.model.Category;
import com.onlinestore.model.CategoryStatus;
import com.onlinestore.model.UserRole;
import com.onlinestore.service.category.CategoryService.Form;
import com.onlinestore.service.category.CategoryService.MutationStatus;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CategoryServiceTest {
    private final MemoryCategoryDao dao = new MemoryCategoryDao();
    private final CategoryService service = new CategoryService(dao);
    private final AuthenticatedUser admin = new AuthenticatedUser(1, "admin@example.test", "Admin", UserRole.ADMIN);
    private final AuthenticatedUser agent = new AuthenticatedUser(2, "agent@example.test", "Agent", UserRole.AGENT);
    private final Form valid = new Form("  Đồ chơi  ", "do-choi", "  Hàng sưu tầm  ", "ACTIVE");

    @Test
    void adminCanCreateReadUpdateAndSoftDelete() {
        assertEquals(MutationStatus.SUCCESS, service.create(admin, valid).status());
        assertEquals(new Category(1, "Đồ chơi", "do-choi", "Hàng sưu tầm", CategoryStatus.ACTIVE),
                service.find(1).orElseThrow());

        assertEquals(MutationStatus.SUCCESS, service.update(admin, 1, new Form(
                "Artbook", "artbook", "", "INACTIVE")).status());
        assertEquals(new Category(1, "Artbook", "artbook", null, CategoryStatus.INACTIVE),
                service.find(1).orElseThrow());

        assertEquals(MutationStatus.SUCCESS, service.delete(admin, 1).status());
        assertEquals(CategoryStatus.DELETED, dao.rows.get(1L).status());
        assertTrue(service.find(1).isEmpty());
        assertTrue(service.list(1, 20).categories().isEmpty());
        assertEquals(MutationStatus.NOT_FOUND, service.update(admin, 1, valid).status());
        assertEquals(MutationStatus.NOT_FOUND, service.delete(admin, 1).status());
    }

    @Test
    void rejectsInvalidFieldsAndMutationByAgent() {
        var result = service.create(admin, new Form(" ", "chữ hoa", "a".repeat(501), "DELETED"));
        assertEquals(MutationStatus.INVALID_INPUT, result.status());
        assertEquals(Set.of("name", "slug", "description", "status"), result.validationErrors().keySet());
        assertEquals(MutationStatus.FORBIDDEN, service.create(agent, valid).status());
        assertEquals(MutationStatus.FORBIDDEN, service.update(agent, 1, valid).status());
        assertEquals(MutationStatus.FORBIDDEN, service.delete(agent, 1).status());
        assertTrue(dao.rows.isEmpty());
    }

    @Test
    void reportsDuplicateAndBoundsPagination() {
        service.create(admin, valid);
        assertEquals(MutationStatus.DUPLICATE, service.create(admin, valid).status());
        service.create(admin, new Form("Artbook", "artbook", null, "ACTIVE"));
        assertEquals(MutationStatus.DUPLICATE, service.update(admin, 2, valid).status());
        var firstPage = service.list(0, 1);
        assertEquals(1, firstPage.page());
        assertEquals(1, firstPage.categories().size());
        assertTrue(firstPage.hasNext());
        assertFalse(service.list(2, 1).hasNext());
        assertEquals(100, service.list(1, 500).size());
    }

    private static class MemoryCategoryDao implements CategoryDao {
        private final Map<Long, Category> rows = new LinkedHashMap<>();

        @Override
        public List<Category> findForManagement(int limit, long offset) {
            return rows.values().stream().filter(category -> category.status() != CategoryStatus.DELETED)
                    .skip(offset).limit(limit).toList();
        }

        @Override
        public Optional<Category> findById(long id) {
            return Optional.ofNullable(rows.get(id)).filter(category -> category.status() != CategoryStatus.DELETED);
        }

        @Override
        public void create(Category category) {
            rejectDuplicate(category);
            long id = rows.size() + 1L;
            rows.put(id, new Category(id, category.name(), category.slug(), category.description(), category.status()));
        }

        @Override
        public boolean update(Category category) {
            if (findById(category.id()).isEmpty()) {
                return false;
            }
            rejectDuplicate(category);
            rows.put(category.id(), category);
            return true;
        }

        @Override
        public boolean delete(long id) {
            return findById(id).map(category -> {
                rows.put(id, new Category(id, category.name(), category.slug(), category.description(), CategoryStatus.DELETED));
                return true;
            }).orElse(false);
        }

        private void rejectDuplicate(Category category) {
            if (rows.values().stream().anyMatch(row -> row.id() != category.id()
                    && (row.name().equals(category.name()) || row.slug().equals(category.slug())))) {
                throw new DuplicateCategoryException(null);
            }
        }
    }
}
