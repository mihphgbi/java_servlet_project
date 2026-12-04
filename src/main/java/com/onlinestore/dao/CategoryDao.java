package com.onlinestore.dao;

import com.onlinestore.model.Category;

import java.util.List;
import java.util.Optional;

public interface CategoryDao {
    List<Category> findForManagement(int limit, long offset);

    Optional<Category> findById(long id);

    void create(Category category);

    boolean update(Category category);

    boolean delete(long id);
}
