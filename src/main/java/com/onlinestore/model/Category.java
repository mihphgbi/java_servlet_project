package com.onlinestore.model;

public record Category(long id, String name, String slug, String description, CategoryStatus status) {
    public Category(long id, String name, String slug) {
        this(id, name, slug, null, CategoryStatus.ACTIVE);
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public String getDescription() {
        return description;
    }

    public CategoryStatus getStatus() {
        return status;
    }
}
