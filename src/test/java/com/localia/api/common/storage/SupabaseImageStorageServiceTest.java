package com.localia.api.common.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.client.ExpectedCount.once;

class SupabaseImageStorageServiceTest {

    private static final String SUPABASE_URL = "https://test.supabase.co";
    private static final String SECRET_KEY = "test-secret-key";
    private static final String BUCKET = "test-images";
    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    private MockRestServiceServer server;
    private SupabaseImageStorageService storageService;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();

        SupabaseImageStorageProperties properties = new SupabaseImageStorageProperties();
        properties.setUrl(SUPABASE_URL);
        properties.setSecretKey(SECRET_KEY);
        properties.setBucket(BUCKET);
        storageService = new SupabaseImageStorageService(properties, builder);
    }

    @Test
    void store_uploadsToConfiguredBucketWithPrivateCredentialsAndReturnsPublicUrl() {
        server.expect(once(), requestTo(org.hamcrest.Matchers.matchesPattern(
                        SUPABASE_URL + "/storage/v1/object/" + BUCKET
                                + "/businesses/42/[0-9a-f-]{36}\\.png"
                )))
                .andExpect(method(POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + SECRET_KEY))
                .andExpect(header("apikey", SECRET_KEY))
                .andExpect(header("x-upsert", "false"))
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(PNG_SIGNATURE))
                .andRespond(withSuccess());

        String imageUrl = storageService.store(
                new MockMultipartFile("file", "client-name.png", "image/png", PNG_SIGNATURE),
                "businesses/42"
        );

        assertTrue(imageUrl.matches(
                SUPABASE_URL + "/storage/v1/object/public/" + BUCKET
                        + "/businesses/42/[0-9a-f-]{36}\\.png"
        ));
        server.verify();
    }

    @Test
    void delete_removesPreviouslyUploadedObjectFromConfiguredBucket() {
        server.expect(once(), requestTo(SUPABASE_URL + "/storage/v1/object/" + BUCKET))
                .andExpect(method(DELETE))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + SECRET_KEY))
                .andExpect(header("apikey", SECRET_KEY))
                .andExpect(jsonPath("$.prefixes[0]").value("businesses/42/previous-image.png"))
                .andRespond(withSuccess());

        storageService.delete(
                SUPABASE_URL + "/storage/v1/object/public/" + BUCKET
                        + "/businesses/42/previous-image.png"
        );

        server.verify();
    }

    @Test
    void delete_ignoresBlankAndForeignUrls() {
        assertDoesNotThrow(() -> storageService.delete(null));
        assertDoesNotThrow(() -> storageService.delete("   "));
        assertDoesNotThrow(() -> storageService.delete("https://other.supabase.co/image.png"));
        server.verify();
    }

    @Test
    void store_propagatesSupabaseFailures() {
        server.expect(once(), requestTo(org.hamcrest.Matchers.matchesPattern(
                        SUPABASE_URL + "/storage/v1/object/" + BUCKET
                                + "/businesses/42/[0-9a-f-]{36}\\.png"
                )))
                .andRespond(withServerError());

        assertThrows(RestClientResponseException.class, () -> storageService.store(
                new MockMultipartFile("file", "logo.png", "image/png", PNG_SIGNATURE),
                "businesses/42"
        ));

        server.verify();
    }
}
