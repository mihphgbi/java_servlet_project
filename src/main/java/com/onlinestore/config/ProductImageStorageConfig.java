package com.onlinestore.config;

import java.nio.file.Path;

public final class ProductImageStorageConfig {
    private ProductImageStorageConfig() {
    }

    public static Path resolveStorageDirectory() {
        String configured = readSetting("product.image.storage.dir", "PRODUCT_IMAGE_STORAGE_DIR");
        if (configured != null) {
            return Path.of(configured).toAbsolutePath().normalize();
        }

        String catalinaBase = System.getProperty("catalina.base");
        Path baseDirectory = catalinaBase == null || catalinaBase.isBlank()
                ? Path.of(System.getProperty("java.io.tmpdir"))
                : Path.of(catalinaBase);
        return baseDirectory.resolve("serein-product-images").toAbsolutePath().normalize();
    }

    private static String readSetting(String systemProperty, String environmentVariable) {
        String value = System.getProperty(systemProperty);
        if (value == null || value.isBlank()) {
            value = System.getenv(environmentVariable);
        }
        return value == null || value.isBlank() ? null : value.trim();
    }
}
