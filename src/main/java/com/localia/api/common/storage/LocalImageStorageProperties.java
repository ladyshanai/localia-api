package com.localia.api.common.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration for storing images on the local filesystem.
 */
@ConfigurationProperties(prefix = "app.storage.local")
public class LocalImageStorageProperties {

    /**
     * Directory (relative or absolute) where uploaded files are written.
     */
    private String uploadDir = "uploads";

    /**
     * URL path prefix under which uploaded files are served to clients.
     */
    private String publicUrlPrefix = "/uploads";

    public String getUploadDir() {
        return uploadDir;
    }

    public void setUploadDir(String uploadDir) {
        this.uploadDir = uploadDir;
    }

    public String getPublicUrlPrefix() {
        return publicUrlPrefix;
    }

    public void setPublicUrlPrefix(String publicUrlPrefix) {
        this.publicUrlPrefix = publicUrlPrefix;
    }
}
