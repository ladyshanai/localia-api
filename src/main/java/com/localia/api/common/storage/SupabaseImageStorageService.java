package com.localia.api.common.storage;

import org.springframework.http.MediaType;
import org.springframework.http.HttpMethod;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class SupabaseImageStorageService implements ImageStorageService {

    private final String baseUrl;
    private final String secretKey;
    private final String bucket;
    private final RestClient restClient;

    @Autowired
    public SupabaseImageStorageService(SupabaseImageStorageProperties properties) {
        this(properties, RestClient.builder());
    }

    public SupabaseImageStorageService(
            SupabaseImageStorageProperties properties,
            RestClient.Builder restClientBuilder
    ) {
        URI storageUri = URI.create(requireText(properties.getUrl(), "SUPABASE_URL"));
        if (!("http".equalsIgnoreCase(storageUri.getScheme())
                || "https".equalsIgnoreCase(storageUri.getScheme()))
                || !StringUtils.hasText(storageUri.getHost())
                || (StringUtils.hasText(storageUri.getRawPath()) && !"/".equals(storageUri.getRawPath()))
                || storageUri.getRawQuery() != null
                || storageUri.getRawFragment() != null) {
            throw new IllegalArgumentException("SUPABASE_URL must be an absolute HTTP(S) URL without a path.");
        }

        this.baseUrl = properties.getUrl().replaceAll("/+$", "");
        this.secretKey = requireText(properties.getSecretKey(), "SUPABASE_SECRET_KEY");
        this.bucket = requireText(properties.getBucket(), "SUPABASE_STORAGE_BUCKET");
        this.restClient = restClientBuilder.build();
    }

    @Override
    public String store(MultipartFile file, String folder) {
        String contentType = requireText(file.getContentType(), "Image content type");
        String extension = extensionFor(contentType);
        String objectPath = objectPath(folder, UUID.randomUUID() + extension);

        try {
            restClient.post()
                    .uri(objectUri("object", objectPath))
                    .header("Authorization", "Bearer " + secretKey)
                    .header("apikey", secretKey)
                    .header("x-upsert", "false")
                    .contentType(MediaType.parseMediaType(contentType))
                    .body(file.getBytes())
                    .retrieve()
                    .toBodilessEntity();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read uploaded image", e);
        }

        return baseUrl + "/storage/v1/object/public/" + encodeSegment(bucket) + "/" + encodePath(objectPath);
    }

    @Override
    public void delete(String imageUrl) {
        if (!StringUtils.hasText(imageUrl)) {
            return;
        }

        String objectPath = getObjectPath(imageUrl);
        if (objectPath == null) {
            return;
        }

        restClient.method(HttpMethod.DELETE)
                .uri(objectUri("object", ""))
                .header("Authorization", "Bearer " + secretKey)
                .header("apikey", secretKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new RemoveObjectsRequest(List.of(objectPath)))
                .retrieve()
                .toBodilessEntity();
    }

    private URI objectUri(String endpoint, String objectPath) {
        String path = baseUrl + "/storage/v1/" + endpoint + "/" + encodeSegment(bucket);
        if (!objectPath.isEmpty()) {
            path += "/" + encodePath(objectPath);
        }
        return URI.create(path);
    }

    private String getObjectPath(String imageUrl) {
        URI uri;
        try {
            uri = URI.create(imageUrl);
        } catch (IllegalArgumentException e) {
            return null;
        }

        URI configuredBase = URI.create(baseUrl);
        if (!configuredBase.getScheme().equalsIgnoreCase(uri.getScheme())
                || !configuredBase.getHost().equalsIgnoreCase(uri.getHost())
                || configuredBase.getPort() != uri.getPort()
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null) {
            return null;
        }

        String publicBucketPrefix = "/storage/v1/object/public/" + encodeSegment(bucket) + "/";
        String rawPath = uri.getRawPath();
        if (rawPath == null || !rawPath.startsWith(publicBucketPrefix)) {
            return null;
        }

        String encodedObjectPath = rawPath.substring(publicBucketPrefix.length());
        if (encodedObjectPath.isEmpty()) {
            return null;
        }

        String objectPath = UriUtils.decode(encodedObjectPath, StandardCharsets.UTF_8);
        if (Arrays.stream(objectPath.split("/", -1))
                .anyMatch(segment -> segment.isBlank() || ".".equals(segment) || "..".equals(segment))) {
            return null;
        }
        return objectPath;
    }

    private String objectPath(String folder, String filename) {
        String safeFolder = requireText(folder, "Image folder");
        List<String> segments = Arrays.asList(safeFolder.split("/", -1));
        if (segments.stream().anyMatch(segment ->
                segment.isBlank() || ".".equals(segment) || "..".equals(segment) || segment.contains("\\"))) {
            throw new IllegalArgumentException("Image folder contains an invalid path segment.");
        }
        return safeFolder + "/" + filename;
    }

    private String encodePath(String path) {
        return Arrays.stream(path.split("/", -1))
                .map(this::encodeSegment)
                .reduce((first, second) -> first + "/" + second)
                .orElseThrow();
    }

    private String encodeSegment(String segment) {
        return UriUtils.encodePathSegment(segment, StandardCharsets.UTF_8);
    }

    private String extensionFor(String contentType) {
        return switch (contentType.toLowerCase(Locale.ROOT)) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> throw new IllegalArgumentException("Unsupported image content type.");
        };
    }

    private String requireText(String value, String propertyName) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalArgumentException(propertyName + " must be configured.");
        }
        return value;
    }

    private record RemoveObjectsRequest(List<String> prefixes) {
    }
}
