package com.onlinestore.model;

import java.util.Arrays;

public record ProductImageUpload(String originalFilename, String contentType, byte[] content) {
    public ProductImageUpload {
        originalFilename = originalFilename == null ? "" : originalFilename;
        contentType = contentType == null ? "" : contentType;
        content = content == null ? new byte[0] : Arrays.copyOf(content, content.length);
    }

    @Override
    public byte[] content() {
        return Arrays.copyOf(content, content.length);
    }

    public int size() {
        return content.length;
    }
}
