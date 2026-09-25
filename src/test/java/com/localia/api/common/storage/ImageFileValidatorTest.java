package com.localia.api.common.storage;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ImageFileValidatorTest {

    private final ImageFileValidator validator = new ImageFileValidator();

    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x00
    };

    private static final byte[] JPEG_SIGNATURE = {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x00, 0x00, 0x00
    };

    private static final byte[] WEBP_SIGNATURE = {
            'R', 'I', 'F', 'F', 0x00, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P'
    };

    @Test
    void validate_doesNotThrow_whenPngContentMatchesDeclaredType() {
        MockMultipartFile file = new MockMultipartFile("file", "logo.png", "image/png", PNG_SIGNATURE);

        assertDoesNotThrow(() -> validator.validate(file));
    }

    @Test
    void validate_doesNotThrow_whenJpegContentMatchesDeclaredType() {
        MockMultipartFile file = new MockMultipartFile("file", "logo.jpg", "image/jpeg", JPEG_SIGNATURE);

        assertDoesNotThrow(() -> validator.validate(file));
    }

    @Test
    void validate_doesNotThrow_whenWebpContentMatchesDeclaredType() {
        MockMultipartFile file = new MockMultipartFile("file", "logo.webp", "image/webp", WEBP_SIGNATURE);

        assertDoesNotThrow(() -> validator.validate(file));
    }

    @Test
    void validate_throws_whenFileIsEmpty() {
        MockMultipartFile file = new MockMultipartFile("file", "logo.png", "image/png", new byte[0]);

        assertThrows(InvalidImageFileException.class, () -> validator.validate(file));
    }

    @Test
    void validate_throws_whenContentTypeNotAllowed() {
        MockMultipartFile file = new MockMultipartFile("file", "logo.gif", "image/gif", PNG_SIGNATURE);

        assertThrows(InvalidImageFileException.class, () -> validator.validate(file));
    }

    @Test
    void validate_throws_whenFileExceedsMaxSize() {
        byte[] oversizedContent = new byte[6 * 1024 * 1024];
        System.arraycopy(PNG_SIGNATURE, 0, oversizedContent, 0, PNG_SIGNATURE.length);
        MockMultipartFile file = new MockMultipartFile("file", "logo.png", "image/png", oversizedContent);

        assertThrows(InvalidImageFileException.class, () -> validator.validate(file));
    }

    @Test
    void validate_throws_whenDeclaredTypeIsPngButContentIsNotPng() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "logo.png",
                "image/png",
                "not-a-real-png".getBytes()
        );

        assertThrows(InvalidImageFileException.class, () -> validator.validate(file));
    }

    @Test
    void validate_throws_whenDeclaredTypeIsJpegButContentIsActuallyPng() {
        MockMultipartFile file = new MockMultipartFile("file", "logo.jpg", "image/jpeg", PNG_SIGNATURE);

        assertThrows(InvalidImageFileException.class, () -> validator.validate(file));
    }
}
