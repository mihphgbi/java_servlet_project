package com.onlinestore.service.category;

import com.onlinestore.dao.CategoryDao;
import com.onlinestore.exception.DuplicateCategoryException;
import com.onlinestore.model.AuthenticatedUser;
import com.onlinestore.model.Category;
import com.onlinestore.model.CategoryStatus;
import com.onlinestore.model.UserRole;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

public class CategoryService {
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final Pattern SLUG_PATTERN = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");

    private final CategoryDao categoryDao;

    public CategoryService(CategoryDao categoryDao) {
        this.categoryDao = categoryDao;
    }

    public CategoryPage list(int requestedPage, int requestedSize) {
        int page = Math.max(1, requestedPage);
        int size = requestedSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(requestedSize, MAX_PAGE_SIZE);
        List<Category> categories = categoryDao.findForManagement(size + 1, (page - 1L) * size);
        return new CategoryPage(List.copyOf(categories.subList(0, Math.min(size, categories.size()))),
                page, size, categories.size() > size);
    }

    public Optional<Category> find(long id) {
        return categoryDao.findById(id);
    }

    public MutationResult create(AuthenticatedUser actor, Form form) {
        return save(actor, null, form);
    }

    public MutationResult update(AuthenticatedUser actor, long id, Form form) {
        return save(actor, id, form);
    }

    public MutationResult delete(AuthenticatedUser actor, long id) {
        if (!canEdit(actor)) {
            return result(MutationStatus.FORBIDDEN);
        }
        return result(id > 0 && categoryDao.delete(id) ? MutationStatus.SUCCESS : MutationStatus.NOT_FOUND);
    }

    public boolean canEdit(AuthenticatedUser actor) {
        return actor != null && actor.getRole() == UserRole.ADMIN;
    }

    private MutationResult save(AuthenticatedUser actor, Long id, Form form) {
        if (!canEdit(actor)) {
            return result(MutationStatus.FORBIDDEN);
        }
        if (id != null && id <= 0) {
            return result(MutationStatus.NOT_FOUND);
        }
        String name = trim(form.name());
        String slug = trim(form.slug());
        String description = trim(form.description());
        CategoryStatus status = switch (trim(form.status())) {
            case "ACTIVE" -> CategoryStatus.ACTIVE;
            case "INACTIVE" -> CategoryStatus.INACTIVE;
            default -> null;
        };
        Map<String, String> errors = new LinkedHashMap<>();
        if (name.isEmpty() || name.length() > 120) {
            errors.put("name", "Nhập tên danh mục từ 1 đến 120 ký tự.");
        }
        if (slug.length() > 140 || !SLUG_PATTERN.matcher(slug).matches()) {
            errors.put("slug", "Nhập slug tối đa 140 ký tự, dùng chữ thường, số và dấu gạch ngang giữa các từ.");
        }
        if (description.length() > 500) {
            errors.put("description", "Mô tả tối đa 500 ký tự.");
        }
        if (status == null) {
            errors.put("status", "Chọn trạng thái trong danh sách.");
        }
        if (!errors.isEmpty()) {
            return new MutationResult(MutationStatus.INVALID_INPUT, Map.copyOf(errors));
        }

        Category category = new Category(id == null ? 0 : id, name, slug,
                description.isEmpty() ? null : description, status);
        try {
            if (id == null) {
                categoryDao.create(category);
                return result(MutationStatus.SUCCESS);
            }
            return result(categoryDao.update(category) ? MutationStatus.SUCCESS : MutationStatus.NOT_FOUND);
        } catch (DuplicateCategoryException exception) {
            return result(MutationStatus.DUPLICATE);
        }
    }

    private static String trim(String value) {
        return value == null ? "" : value.strip();
    }

    private static MutationResult result(MutationStatus status) {
        return new MutationResult(status, Map.of());
    }

    public record Form(String name, String slug, String description, String status) {
        public static Form from(Category category) {
            return new Form(category.name(), category.slug(), category.description(), category.status().name());
        }
    }

    public record CategoryPage(List<Category> categories, int page, int size, boolean hasNext) {
    }

    public record MutationResult(MutationStatus status, Map<String, String> validationErrors) {
    }

    public enum MutationStatus {
        SUCCESS,
        INVALID_INPUT,
        DUPLICATE,
        FORBIDDEN,
        NOT_FOUND
    }
}
