package com.localia.api.item.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.localia.api.business.entity.Business;
import com.localia.api.business.repository.BusinessRepository;
import com.localia.api.catalog.entity.Catalog;
import com.localia.api.catalog.repository.CatalogRepository;
import com.localia.api.category.entity.Category;
import com.localia.api.category.repository.CategoryRepository;
import com.localia.api.common.storage.ImageStorageService;
import com.localia.api.item.entity.Item;
import com.localia.api.item.repository.ItemRepository;
import com.localia.api.user.entity.User;
import com.localia.api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

import java.math.BigDecimal;
import java.util.Collections;
import java.util.UUID;

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class ItemImageUploadIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private CatalogRepository catalogRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ItemRepository itemRepository;

    @MockitoBean
    private ImageStorageService imageStorageService;

    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x00
    };

    private static final byte[] JPEG_SIGNATURE = {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x00, 0x00, 0x00
    };

    private Business business;
    private Catalog catalog;
    private Category category;
    private Item item;
    private Business otherOwnerBusiness;
    private Catalog otherOwnerCatalog;
    private Category otherOwnerCategory;
    private Item otherOwnerItem;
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
        owner.setGoogleSub("google-sub-owner");
        owner.setEmail("owner@example.com");
        owner.setName("Owner");
        owner.setActive(true);
        userRepository.save(owner);

        User otherOwner = new User();
        otherOwner.setGoogleSub("google-sub-other");
        otherOwner.setEmail("other@example.com");
        otherOwner.setName("Other Owner");
        otherOwner.setActive(true);
        userRepository.save(otherOwner);

        business = new Business();
        business.setOwner(owner);
        business.setName("Localia Business");
        business.setSlug("localia-business");
        business.setActive(true);
        businessRepository.save(business);

        catalog = new Catalog();
        catalog.setBusiness(business);
        catalog.setName("Catalog principal");
        catalog.setCurrency("ARS");
        catalog.setActive(true);
        catalogRepository.save(catalog);

        category = new Category();
        category.setCatalog(catalog);
        category.setName("Categoria principal");
        category.setDisplayOrder(1);
        category.setActive(true);
        categoryRepository.save(category);

        item = createItem(category, "Item principal");

        otherOwnerBusiness = new Business();
        otherOwnerBusiness.setOwner(otherOwner);
        otherOwnerBusiness.setName("Other Business");
        otherOwnerBusiness.setSlug("other-business");
        otherOwnerBusiness.setActive(true);
        businessRepository.save(otherOwnerBusiness);

        otherOwnerCatalog = new Catalog();
        otherOwnerCatalog.setBusiness(otherOwnerBusiness);
        otherOwnerCatalog.setName("Other catalog");
        otherOwnerCatalog.setCurrency("ARS");
        otherOwnerCatalog.setActive(true);
        catalogRepository.save(otherOwnerCatalog);

        otherOwnerCategory = new Category();
        otherOwnerCategory.setCatalog(otherOwnerCatalog);
        otherOwnerCategory.setName("Other category");
        otherOwnerCategory.setDisplayOrder(1);
        otherOwnerCategory.setActive(true);
        categoryRepository.save(otherOwnerCategory);

        otherOwnerItem = createItem(otherOwnerCategory, "Other item");

        ownerAuthentication = new UsernamePasswordAuthenticationToken(
                owner,
                null,
                Collections.emptyList()
        );
    }

    private Item createItem(Category category, String name) {
        Item newItem = new Item();
        newItem.setCategory(category);
        newItem.setName(name);
        newItem.setDescription("descripcion");
        newItem.setPrice(new BigDecimal("100.00"));
        newItem.setAvailable(true);
        newItem.setActive(true);
        newItem.setDisplayOrder(1);
        return itemRepository.save(newItem);
    }

    private String uploadUrl(Long businessId, Long catalogId, Long categoryId, Long itemId) {
        return "/api/businesses/%d/catalogs/%d/categories/%d/items/%d/image"
                .formatted(businessId, catalogId, categoryId, itemId);
    }

    @Test
    void uploadImage_returns200AndSetsImageUrl_whenFileIsValidImage() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "item.png", "image/png", PNG_SIGNATURE);

        mockMvc.perform(multipart(uploadUrl(business.getId(), catalog.getId(), category.getId(), item.getId()))
                        .file(file)
                        .with(SecurityMockMvcRequestPostProcessors.authentication(ownerAuthentication)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageUrl").value(startsWith(
                        "https://test.supabase.co/storage/v1/object/public/test-images/items/"
                                + item.getId() + "/"
                )));
    }

    @Test
    void uploadImage_returns400_whenFileContentDoesNotMatchDeclaredType() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "item.png",
                "image/png",
                "not-a-real-png".getBytes()
        );

        mockMvc.perform(multipart(uploadUrl(business.getId(), catalog.getId(), category.getId(), item.getId()))
                        .file(file)
                        .with(SecurityMockMvcRequestPostProcessors.authentication(ownerAuthentication)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uploadImage_returns400_whenContentTypeNotAllowed() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "item.gif", "image/gif", PNG_SIGNATURE);

        mockMvc.perform(multipart(uploadUrl(business.getId(), catalog.getId(), category.getId(), item.getId()))
                        .file(file)
                        .with(SecurityMockMvcRequestPostProcessors.authentication(ownerAuthentication)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uploadImage_returns400_whenFileIsEmpty() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "item.png", "image/png", new byte[0]);

        mockMvc.perform(multipart(uploadUrl(business.getId(), catalog.getId(), category.getId(), item.getId()))
                        .file(file)
                        .with(SecurityMockMvcRequestPostProcessors.authentication(ownerAuthentication)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uploadImage_returns401_whenNotAuthenticated() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "item.png", "image/png", PNG_SIGNATURE);

        mockMvc.perform(multipart(uploadUrl(business.getId(), catalog.getId(), category.getId(), item.getId()))
                        .file(file))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void uploadImage_returns404_whenItemBelongsToAnotherOwnersBusiness() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "item.png", "image/png", PNG_SIGNATURE);

        mockMvc.perform(multipart(uploadUrl(
                        otherOwnerBusiness.getId(),
                        otherOwnerCatalog.getId(),
                        otherOwnerCategory.getId(),
                        otherOwnerItem.getId()
                ))
                        .file(file)
                        .with(SecurityMockMvcRequestPostProcessors.authentication(ownerAuthentication)))
                .andExpect(status().isNotFound());
    }

    @Test
    void uploadImage_returns404_whenCatalogDoesNotBelongToBusiness() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "item.png", "image/png", PNG_SIGNATURE);

        mockMvc.perform(multipart(uploadUrl(
                        business.getId(),
                        otherOwnerCatalog.getId(),
                        category.getId(),
                        item.getId()
                ))
                        .file(file)
                        .with(SecurityMockMvcRequestPostProcessors.authentication(ownerAuthentication)))
                .andExpect(status().isNotFound());
    }

    @Test
    void uploadImage_deletesPreviousImage_whenReplacedByNewUpload() throws Exception {
        MockMultipartFile firstFile = new MockMultipartFile("file", "item.png", "image/png", PNG_SIGNATURE);

        String firstResponse = mockMvc.perform(
                        multipart(uploadUrl(business.getId(), catalog.getId(), category.getId(), item.getId()))
                                .file(firstFile)
                                .with(SecurityMockMvcRequestPostProcessors.authentication(ownerAuthentication)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String firstImageUrl = new ObjectMapper().readTree(firstResponse).get("imageUrl").asText();

        MockMultipartFile secondFile = new MockMultipartFile("file", "item.jpg", "image/jpeg", JPEG_SIGNATURE);

        mockMvc.perform(multipart(uploadUrl(business.getId(), catalog.getId(), category.getId(), item.getId()))
                        .file(secondFile)
                        .with(SecurityMockMvcRequestPostProcessors.authentication(ownerAuthentication)))
                .andExpect(status().isOk());

        verify(imageStorageService).delete(eq(firstImageUrl));
    }
}
