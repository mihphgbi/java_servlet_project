package com.onlinestore.service.product.storage;

import com.onlinestore.model.ProductImageUpload;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

public interface ProductImageStorage {
    StoredProductImage store(ProductImageUpload upload, String detectedContentType);

    void delete(String storageKey);

    Optional<StoredImageContent> open(String storageKey);

    record StoredProductImage(String storageKey, String imageUrl) {
    }

    record StoredImageContent(InputStream inputStream, String contentType, long sizeBytes) implements AutoCloseable {
        @Override
        public void close() throws IOException {
            inputStream.close();
        }
    }
}
