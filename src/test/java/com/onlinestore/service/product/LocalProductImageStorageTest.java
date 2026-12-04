package com.onlinestore.service.product;

import com.onlinestore.model.ProductImageUpload;
import com.onlinestore.service.product.storage.LocalProductImageStorage;
import com.onlinestore.service.product.storage.ProductImageStorage.StoredImageContent;
import com.onlinestore.service.product.storage.ProductImageStorage.StoredProductImage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalProductImageStorageTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void storesServesAndDeletesImageOutsideWebRoot() throws Exception {
        LocalProductImageStorage storage = new LocalProductImageStorage(temporaryDirectory);
        byte[] content = new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};

        StoredProductImage stored = storage.store(
                new ProductImageUpload("ảnh sản phẩm.png", "image/png", content),
                "image/png"
        );

        assertTrue(stored.imageUrl().startsWith("/product-images/"));
        assertTrue(storage.open(stored.storageKey()).isPresent());
        try (StoredImageContent opened = storage.open(stored.storageKey()).orElseThrow()) {
            assertEquals("image/png", opened.contentType());
            assertArrayEquals(content, opened.inputStream().readAllBytes());
        }

        storage.delete(stored.storageKey());

        assertFalse(storage.open(stored.storageKey()).isPresent());
        assertTrue(storage.open("../outside.png").isEmpty());
    }
}
