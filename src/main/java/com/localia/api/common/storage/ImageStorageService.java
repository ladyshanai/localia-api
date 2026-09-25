package com.localia.api.common.storage;

import org.springframework.web.multipart.MultipartFile;

/**
 * Abstraction over where uploaded images are physically stored.
 * <p>
 * Implementations decide how and where files are persisted (local disk,
 * Cloudinary, S3, etc.) and return a publicly accessible URL for the
 * stored image. Callers should never rely on the storage mechanism used.
 */
public interface ImageStorageService {

    /**
     * Stores an image file under the given logical folder and returns the
     * publicly accessible URL of the stored image.
     *
     * @param file   the image file to store
     * @param folder logical grouping for the file (e.g. "logos")
     * @return the public URL/path of the stored image
     */
    String store(MultipartFile file, String folder);

    /**
     * Deletes a previously stored image, identified by the public URL/path
     * returned from {@link #store(MultipartFile, String)}.
     * <p>
     * Implementations must safely ignore null/blank URLs and URLs that no
     * longer point to an existing file.
     *
     * @param imageUrl the public URL/path of the image to delete
     */
    void delete(String imageUrl);
}
