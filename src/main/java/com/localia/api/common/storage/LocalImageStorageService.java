package com.localia.api.common.storage;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

/**
 * Stores images on the local filesystem, under a configurable base directory,
 * and exposes them via a configurable public URL prefix.
 * <p>
 * This is a temporary implementation; it can later be swapped for a
 * Cloudinary/S3-backed {@link ImageStorageService} without any changes to
 * calling services.
 */
@Service
public class LocalImageStorageService implements ImageStorageService {

    private final LocalImageStorageProperties properties;

    public LocalImageStorageService(LocalImageStorageProperties properties) {
        this.properties = properties;
    }

    @Override
    public String store(MultipartFile file, String folder) {
        try {
            Path folderPath = Path.of(properties.getUploadDir(), folder).normalize();
            Files.createDirectories(folderPath);

            String fileName = generateFileName(file);
            Path targetPath = folderPath.resolve(fileName);

            file.transferTo(targetPath);

            return properties.getPublicUrlPrefix() + "/" + folder + "/" + fileName;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to store image file", e);
        }
    }

    @Override
    public void delete(String imageUrl) {
        if (!StringUtils.hasText(imageUrl)) {
            return;
        }

        Path targetPath = resolveWithinUploadDir(imageUrl);
        if (targetPath == null) {
            return;
        }

        try {
            Files.deleteIfExists(targetPath);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to delete image file", e);
        }
    }

    /**
     * Resolves the given public image URL to a path inside the configured
     * upload directory, returning {@code null} if the URL does not belong to
     * this storage or would resolve outside the upload directory (path
     * traversal attempt).
     */
    private Path resolveWithinUploadDir(String imageUrl) {
        String publicUrlPrefix = properties.getPublicUrlPrefix();
        if (!imageUrl.startsWith(publicUrlPrefix)) {
            return null;
        }

        String relativePath = imageUrl.substring(publicUrlPrefix.length());
        while (relativePath.startsWith("/")) {
            relativePath = relativePath.substring(1);
        }

        Path uploadDir = Path.of(properties.getUploadDir()).toAbsolutePath().normalize();
        Path targetPath = uploadDir.resolve(relativePath).normalize();

        if (!targetPath.startsWith(uploadDir)) {
            return null;
        }

        return targetPath;
    }

    /**
     * Generates a fresh, server-side filename. The original filename is never
     * reused; only the content type is used to pick a safe extension.
     */
    private String generateFileName(MultipartFile file) {
        return UUID.randomUUID() + extractExtension(file.getContentType());
    }

    private String extractExtension(String contentType) {
        if (contentType == null) {
            return "";
        }

        return switch (contentType.toLowerCase(Locale.ROOT)) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> "";
        };
    }
}
