package com.localia.api.common.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalImageStorageServiceTest {

    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    @TempDir
    Path tempDir;

    private LocalImageStorageService storageService;
    private LocalImageStorageProperties properties;

    @BeforeEach
    void setUp() {
        properties = new LocalImageStorageProperties();
        properties.setUploadDir(tempDir.toString());
        properties.setPublicUrlPrefix("/uploads");

        storageService = new LocalImageStorageService(properties);
    }

    @Test
    void store_thenDelete_removesStoredFile() throws IOException {
        MockMultipartFile file = new MockMultipartFile("file", "logo.png", "image/png", PNG_SIGNATURE);

        String imageUrl = storageService.store(file, "logos");

        Path storedFile = resolveStoredPath(imageUrl);
        assertTrue(Files.exists(storedFile));

        storageService.delete(imageUrl);

        assertFalse(Files.exists(storedFile));
    }

    @Test
    void delete_ignoresNullUrl() {
        assertDoesNotThrow(() -> storageService.delete(null));
    }

    @Test
    void delete_ignoresBlankUrl() {
        assertDoesNotThrow(() -> storageService.delete("   "));
    }

    @Test
    void delete_ignoresUrlForFileThatDoesNotExist() {
        assertDoesNotThrow(() -> storageService.delete("/uploads/logos/does-not-exist.png"));
    }

    @Test
    void delete_ignoresPathTraversalAttempt() throws IOException {
        // A file placed just outside the upload dir must never be deleted,
        // even if the URL attempts to traverse out of the upload directory.
        Path outsideFile = tempDir.resolveSibling("outside-secret.txt");
        Files.writeString(outsideFile, "secret");

        try {
            storageService.delete("/uploads/../outside-secret.txt");

            assertTrue(Files.exists(outsideFile));
        } finally {
            Files.deleteIfExists(outsideFile);
        }
    }

    private Path resolveStoredPath(String imageUrl) {
        String relative = imageUrl.substring(properties.getPublicUrlPrefix().length() + 1);
        return tempDir.resolve(relative);
    }
}
