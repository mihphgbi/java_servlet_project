package com.onlinestore.controller.category;

import com.onlinestore.exception.DataAccessException;
import com.onlinestore.listener.ApplicationContextKeys;
import com.onlinestore.model.AuthenticatedUser;
import com.onlinestore.model.Category;
import com.onlinestore.service.category.CategoryService;
import com.onlinestore.service.category.CategoryService.Form;
import com.onlinestore.service.category.CategoryService.MutationResult;
import com.onlinestore.util.FlashMessages;
import com.onlinestore.util.SessionKeys;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

@WebServlet(
        name = "CategoryServlet",
        urlPatterns = {"/admin/categories", "/admin/categories/create", "/admin/categories/edit", "/admin/categories/delete"}
)
public class CategoryServlet extends HttpServlet {
    private static final Logger LOGGER = LoggerFactory.getLogger(CategoryServlet.class);
    private static final String LIST_PATH = "/admin/categories";
    private static final String CREATE_PATH = "/admin/categories/create";
    private static final String EDIT_PATH = "/admin/categories/edit";
    private static final String DELETE_PATH = "/admin/categories/delete";
    private static final String LIST_VIEW = "/WEB-INF/views/management/categories.jsp";
    private static final String FORM_VIEW = "/WEB-INF/views/management/category-form.jsp";
    private CategoryService categoryService;

    @Override
    public void init() throws ServletException {
        if (!(getServletContext().getAttribute(ApplicationContextKeys.CATEGORY_SERVICE) instanceof CategoryService service)) {
            throw new ServletException("CategoryService chưa được khởi tạo.");
        }
        categoryService = service;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        AuthenticatedUser actor = actor(request);
        boolean canEdit = categoryService.canEdit(actor);
        preparePage(request, response, canEdit);
        try {
            switch (request.getServletPath()) {
                case LIST_PATH -> showList(request, response);
                case CREATE_PATH, EDIT_PATH -> {
                    if (!canEdit) {
                        response.sendError(HttpServletResponse.SC_FORBIDDEN);
                        return;
                    }
                    if (CREATE_PATH.equals(request.getServletPath())) {
                        showForm(request, response, null, new Form("", "", "", "ACTIVE"));
                    } else {
                        showEditForm(request, response);
                    }
                }
                default -> response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            }
        } catch (DataAccessException exception) {
            reportFailure(request, response, exception);
            request.getRequestDispatcher(LIST_VIEW).forward(request, response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        AuthenticatedUser actor = actor(request);
        boolean canEdit = categoryService.canEdit(actor);
        preparePage(request, response, canEdit);
        if (!canEdit) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        switch (request.getServletPath()) {
            case CREATE_PATH -> save(request, response, actor, null);
            case EDIT_PATH, DELETE_PATH -> {
                long id = readId(request);
                if (id <= 0) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã danh mục không hợp lệ.");
                    return;
                }
                if (EDIT_PATH.equals(request.getServletPath())) {
                    save(request, response, actor, id);
                } else {
                    delete(request, response, actor, id);
                }
            }
            default -> response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        }
    }

    private void showList(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        var page = categoryService.list(readInt(request.getParameter("page")), readInt(request.getParameter("size")));
        request.setAttribute("categories", page.categories());
        request.setAttribute("pageNumber", page.page());
        request.setAttribute("pageSize", page.size());
        request.setAttribute("hasNextPage", page.hasNext());
        request.getRequestDispatcher(LIST_VIEW).forward(request, response);
    }

    private void showEditForm(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        long id = readId(request);
        if (id <= 0) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã danh mục không hợp lệ.");
            return;
        }
        Category category = categoryService.find(id).orElse(null);
        if (category == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        showForm(request, response, id, Form.from(category));
    }

    private void save(HttpServletRequest request, HttpServletResponse response, AuthenticatedUser actor, Long id)
            throws ServletException, IOException {
        Form form = new Form(request.getParameter("name"), request.getParameter("slug"),
                request.getParameter("description"), request.getParameter("status"));
        try {
            MutationResult result = id == null ? categoryService.create(actor, form) : categoryService.update(actor, id, form);
            switch (result.status()) {
                case SUCCESS -> redirectWithSuccess(request, response,
                        id == null ? "Đã tạo danh mục." : "Đã cập nhật danh mục.");
                case NOT_FOUND -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
                case FORBIDDEN -> response.sendError(HttpServletResponse.SC_FORBIDDEN);
                case INVALID_INPUT, DUPLICATE -> {
                    request.setAttribute("validationErrors", result.validationErrors());
                    if (result.status() == CategoryService.MutationStatus.DUPLICATE) {
                        response.setStatus(HttpServletResponse.SC_CONFLICT);
                        request.setAttribute("categoryError", "Tên hoặc slug đã được sử dụng, kể cả bởi danh mục đã xóa.");
                    } else {
                        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    }
                    showForm(request, response, id, form);
                }
            }
        } catch (DataAccessException exception) {
            reportFailure(request, response, exception);
            showForm(request, response, id, form);
        }
    }

    private void delete(HttpServletRequest request, HttpServletResponse response, AuthenticatedUser actor, long id)
            throws ServletException, IOException {
        try {
            switch (categoryService.delete(actor, id).status()) {
                case SUCCESS -> redirectWithSuccess(request, response, "Đã xóa danh mục.");
                case NOT_FOUND -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
                case FORBIDDEN -> response.sendError(HttpServletResponse.SC_FORBIDDEN);
                default -> throw new IllegalStateException("Trạng thái xóa danh mục không hợp lệ.");
            }
        } catch (DataAccessException exception) {
            reportFailure(request, response, exception);
            request.getRequestDispatcher(LIST_VIEW).forward(request, response);
        }
    }

    private void showForm(HttpServletRequest request, HttpServletResponse response, Long id, Form form)
            throws ServletException, IOException {
        request.setAttribute("pageTitle", id == null ? "Thêm danh mục" : "Sửa danh mục");
        request.setAttribute("categoryId", id);
        request.setAttribute("categoryFormPath", id == null ? CREATE_PATH : EDIT_PATH);
        request.setAttribute("categoryName", form.name());
        request.setAttribute("categorySlug", form.slug());
        request.setAttribute("categoryDescription", form.description());
        request.setAttribute("categoryStatus", form.status());
        request.getRequestDispatcher(FORM_VIEW).forward(request, response);
    }

    private void preparePage(HttpServletRequest request, HttpServletResponse response, boolean canEdit) {
        request.setAttribute("pageTitle", "Quản lý danh mục");
        request.setAttribute("activePage", "categoryManagement");
        request.setAttribute("canEditCategories", canEdit);
        response.setHeader("Cache-Control", "no-store");
    }

    private void reportFailure(HttpServletRequest request, HttpServletResponse response, DataAccessException exception) {
        LOGGER.error("Không thể xử lý danh mục. [{} {}]", request.getMethod(), request.getServletPath(), exception);
        response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        request.setAttribute("categoryError", "Không thể xử lý danh mục. Vui lòng thử lại sau.");
    }

    private void redirectWithSuccess(HttpServletRequest request, HttpServletResponse response, String message) throws IOException {
        FlashMessages.success(request.getSession(), message);
        response.sendRedirect(request.getContextPath() + LIST_PATH);
    }

    private AuthenticatedUser actor(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? null : (AuthenticatedUser) session.getAttribute(SessionKeys.AUTHENTICATED_USER);
    }

    private long readId(HttpServletRequest request) {
        String value = request.getParameter("id");
        try {
            return value == null ? 0 : Long.parseLong(value.strip());
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private int readInt(String value) {
        try {
            return value == null ? 0 : Integer.parseInt(value.strip());
        } catch (NumberFormatException exception) {
            return 0;
        }
    }
}
