package com.localia.api.business.controller;

import com.localia.api.business.entity.Business;
import com.localia.api.business.repository.BusinessRepository;
import com.localia.api.common.storage.ImageStorageService;
import com.localia.api.team.entity.BusinessMember;
import com.localia.api.team.entity.BusinessRole;
import com.localia.api.team.repository.BusinessMemberRepository;
import com.localia.api.user.entity.User;
import com.localia.api.user.repository.UserRepository;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.Collections;
import java.util.UUID;

import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class BusinessCoverUploadIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private BusinessMemberRepository memberRepository;

    @MockitoBean
    private ImageStorageService imageStorageService;

    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x00
    };

    private static final byte[] JPEG_SIGNATURE = {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x00, 0x00, 0x00
    };

    private Business business;
    private Business otherOwnerBusiness;
    private Authentication ownerAuthentication;

    @BeforeEach
    void setUp() {
        when(imageStorageService.store(any(), anyString()))
                .thenAnswer(invocation -> "https://test.supabase.co/storage/v1/object/public/test-images/"
                        + invocation.getArgument(1) + "/" + UUID.randomUUID() + ".png");

        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();

        User owner = new User();
        owner.setGoogleSub("google-sub-cover-owner");
        owner.setEmail("cover-owner@example.com");
        owner.setName("Cover Owner");
        owner.setActive(true);
        userRepository.save(owner);

        User otherOwner = new User();
        otherOwner.setGoogleSub("google-sub-cover-other");
        otherOwner.setEmail("cover-other@example.com");
        otherOwner.setName("Cover Other Owner");
        otherOwner.setActive(true);
        userRepository.save(otherOwner);

        business = new Business();
        business.setOwner(owner);
        business.setName("Cover Business");
        business.setSlug("cover-business");
        business.setActive(true);
        businessRepository.save(business);
        memberRepository.save(new BusinessMember(business, business.getOwner(), BusinessRole.OWNER));

        otherOwnerBusiness = new Business();
        otherOwnerBusiness.setOwner(otherOwner);
        otherOwnerBusiness.setName("Other Cover Business");
        otherOwnerBusiness.setSlug("other-cover-business");
        otherOwnerBusiness.setActive(true);
        businessRepository.save(otherOwnerBusiness);
        memberRepository.save(new BusinessMember(otherOwnerBusiness, otherOwnerBusiness.getOwner(), BusinessRole.OWNER));

        ownerAuthentication = new UsernamePasswordAuthenticationToken(
                owner,
                null,
                Collections.emptyList()
        );
    }

    @Test
    void uploadCover_returns200AndSetsCoverUrl_whenFileIsValidImage() throws Exception {
        MockMultipartFile file = imageFile("cover.png", "image/png", PNG_SIGNATURE);

        mockMvc.perform(uploadRequest(file, business.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverImageUrl").value(startsWith(
                        "https://test.supabase.co/storage/v1/object/public/test-images/businesses/"
                                + business.getId() + "/cover/"
                )));

        verify(imageStorageService).store(eq(file), eq("businesses/" + business.getId() + "/cover"));
    }

    @Test
    void uploadCover_returns401_whenNotAuthenticated() throws Exception {
        mockMvc.perform(multipart("/api/businesses/{businessId}/cover", business.getId())
                        .file(imageFile("cover.png", "image/png", PNG_SIGNATURE)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void uploadCover_returns404_whenBusinessNotOwnedByUser() throws Exception {
        mockMvc.perform(uploadRequest(imageFile("cover.png", "image/png", PNG_SIGNATURE), otherOwnerBusiness.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void uploadCover_returns400_whenFileIsEmpty() throws Exception {
        mockMvc.perform(uploadRequest(imageFile("cover.png", "image/png", new byte[0]), business.getId()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uploadCover_returns400_whenContentTypeNotAllowed() throws Exception {
        mockMvc.perform(uploadRequest(imageFile("cover.gif", "image/gif", PNG_SIGNATURE), business.getId()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uploadCover_returns400_whenFileContentDoesNotMatchDeclaredType() throws Exception {
        mockMvc.perform(uploadRequest(
                        imageFile("cover.png", "image/png", "not-a-real-png".getBytes()),
                        business.getId()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uploadCover_returns400_whenFileExceedsMaxSize() throws Exception {
        byte[] oversizedContent = new byte[6 * 1024 * 1024];
        System.arraycopy(PNG_SIGNATURE, 0, oversizedContent, 0, PNG_SIGNATURE.length);
        mockMvc.perform(uploadRequest(imageFile("cover.png", "image/png", oversizedContent), business.getId()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uploadCover_deletesPreviousCoverOnlyAfterNewUploadSucceeds() throws Exception {
        String previousCoverUrl = "https://test.supabase.co/storage/v1/object/public/test-images/"
                + "businesses/" + business.getId() + "/cover/previous.png";
        business.setCoverImageUrl(previousCoverUrl);
        businessRepository.saveAndFlush(business);

        MockMultipartFile file = imageFile("cover.jpg", "image/jpeg", JPEG_SIGNATURE);

        mockMvc.perform(uploadRequest(file, business.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverImageUrl").value(startsWith(
                        "https://test.supabase.co/storage/v1/object/public/test-images/businesses/"
                                + business.getId() + "/cover/"
                )));

        InOrder storageOrder = inOrder(imageStorageService);
        storageOrder.verify(imageStorageService).store(eq(file), eq("businesses/" + business.getId() + "/cover"));
        storageOrder.verify(imageStorageService).delete(eq(previousCoverUrl));
    }

    @Test
    void uploadCover_doesNotDeletePreviousCover_whenNewUploadFails() throws Exception {
        String previousCoverUrl = "https://test.supabase.co/storage/v1/object/public/test-images/previous.png";
        business.setCoverImageUrl(previousCoverUrl);
        businessRepository.saveAndFlush(business);
        when(imageStorageService.store(any(), anyString())).thenThrow(new IllegalStateException("Storage failed"));

        assertThrows(ServletException.class, () -> mockMvc.perform(uploadRequest(
                imageFile("cover.png", "image/png", PNG_SIGNATURE),
                business.getId())));

        verify(imageStorageService, never()).delete(previousCoverUrl);
    }

    private MockMultipartFile imageFile(String filename, String contentType, byte[] content) {
        return new MockMultipartFile("file", filename, contentType, content);
    }

    private org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder uploadRequest(
            MockMultipartFile file,
            Long businessId
    ) {
        return multipart("/api/businesses/{businessId}/cover", businessId)
                .file(file)
                .with(SecurityMockMvcRequestPostProcessors.authentication(ownerAuthentication));
    }
}
