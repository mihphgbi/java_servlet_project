package com.onlinestore.service.product.storage;

import com.onlinestore.exception.ProductImageStorageException;
import com.onlinestore.model.ProductImageUpload;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

public class LocalProductImageStorage implements ProductImageStorage {
    private static final Pattern SAFE_STORAGE_KEY = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(?:jpg|png|webp)$"
    );
    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp"
    );

    private final Path storageDirectory;

    public LocalProductImageStorage(Path storageDirectory) {
        this.storageDirectory = storageDirectory.toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.storageDirectory);
        } catch (IOException exception) {
            throw new ProductImageStorageException("Không thể khởi tạo thư mục lưu ảnh sản phẩm.", exception);
        }
    }

    @Override
    public StoredProductImage store(ProductImageUpload upload, String detectedContentType) {
        String extension = EXTENSIONS.get(detectedContentType);
        if (extension == null) {
            throw new IllegalArgumentException("Định dạng ảnh không được hỗ trợ.");
        }

        String storageKey = UUID.randomUUID() + extension;
        Path target = resolve(storageKey);
        try {
            Files.write(target, upload.content(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return new StoredProductImage(storageKey, "/product-images/" + storageKey);
        } catch (IOException exception) {
            throw new ProductImageStorageException("Không thể lưu ảnh sản phẩm.", exception);
        }
    }

    @Override
    public void delete(String storageKey) {
        if (!isSafeKey(storageKey)) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(storageKey));
        } catch (IOException exception) {
            throw new ProductImageStorageException("Không thể xóa ảnh sản phẩm.", exception);
        }
    }

    @Override
    public Optional<StoredImageContent> open(String storageKey) {
        if (!isSafeKey(storageKey)) {
            return Optional.empty();
        }
        Path source = resolve(storageKey);
        if (!Files.isRegularFile(source)) {
            return Optional.empty();
        }
        try {
            InputStream inputStream = Files.newInputStream(source, StandardOpenOption.READ);
            return Optional.of(new StoredImageContent(
                    inputStream,
                    contentType(storageKey),
                    Files.size(source)
            ));
        } catch (IOException exception) {
            throw new ProductImageStorageException("Không thể đọc ảnh sản phẩm.", exception);
        }
    }

    private Path resolve(String storageKey) {
        Path resolved = storageDirectory.resolve(storageKey).normalize();
        if (!resolved.startsWith(storageDirectory)) {
            throw new IllegalArgumentException("Khóa lưu trữ ảnh không hợp lệ.");
        }
        return resolved;
    }

    private boolean isSafeKey(String storageKey) {
        return storageKey != null && SAFE_STORAGE_KEY.matcher(storageKey).matches();
    }

    private String contentType(String storageKey) {
        if (storageKey.endsWith(".jpg")) {
            return "image/jpeg";
        }
        if (storageKey.endsWith(".png")) {
            return "image/png";
        }
        return "image/webp";
    }
}
