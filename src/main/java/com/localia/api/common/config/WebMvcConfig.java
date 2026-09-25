package com.localia.api.common.config;

import com.localia.api.common.storage.LocalImageStorageProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;

/**
 * Exposes locally stored images (e.g. business logos) so the browser can
 * access them via HTTP under the configured public URL prefix.
 */
@Configuration
@EnableConfigurationProperties(LocalImageStorageProperties.class)
public class WebMvcConfig implements WebMvcConfigurer {

    private final LocalImageStorageProperties storageProperties;

    public WebMvcConfig(LocalImageStorageProperties storageProperties) {
        this.storageProperties = storageProperties;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String uploadLocation = Path.of(storageProperties.getUploadDir())
                .toAbsolutePath()
                .normalize()
                .toUri()
                .toString();

        registry.addResourceHandler(storageProperties.getPublicUrlPrefix() + "/**")
                .addResourceLocations(uploadLocation);
    }
}
