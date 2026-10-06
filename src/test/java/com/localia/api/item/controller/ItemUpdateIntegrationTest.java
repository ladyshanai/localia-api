package com.localia.api.item.controller;

import com.localia.api.business.entity.Business;
import com.localia.api.business.repository.BusinessRepository;
import com.localia.api.catalog.entity.Catalog;
import com.localia.api.catalog.repository.CatalogRepository;
import com.localia.api.category.entity.Category;
import com.localia.api.category.repository.CategoryRepository;
import com.localia.api.item.entity.Item;
import com.localia.api.item.repository.ItemRepository;
import com.localia.api.user.entity.User;
import com.localia.api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.Collections;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class ItemUpdateIntegrationTest {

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

    private Business business;
    private Catalog catalog;
    private Category category;
    private Item item;
    private Authentication ownerAuthentication;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();

        User owner = new User();
        owner.setGoogleSub("google-sub-item-update-owner");
        owner.setEmail("item-update-owner@example.com");
        owner.setName("Item Update Owner");
        owner.setActive(true);
        userRepository.save(owner);

        business = new Business();
        business.setOwner(owner);
        business.setName("Item Update Business");
        business.setSlug("item-update-business");
        business.setActive(true);
        businessRepository.save(business);

        catalog = new Catalog();
        catalog.setBusiness(business);
        catalog.setName("Item Update Catalog");
        catalog.setCurrency("ARS");
        catalog.setActive(true);
        catalogRepository.save(catalog);

        category = new Category();
        category.setCatalog(catalog);
        category.setName("Item Update Category");
        category.setDisplayOrder(1);
        category.setActive(true);
        categoryRepository.save(category);

        item = new Item();
        item.setCategory(category);
        item.setName("Item to update");
        item.setPrice(new BigDecimal("100.00"));
        item.setPromotionalPrice(new BigDecimal("80.00"));
        item.setUnit("kg");
        item.setActive(true);
        itemRepository.save(item);

        ownerAuthentication = new UsernamePasswordAuthenticationToken(
                owner,
                null,
                Collections.emptyList()
        );
    }

    @Test
    void updateItem_clearsUnitAndPromotionalPrice_whenRequestValuesAreNull() throws Exception {
        mockMvc.perform(put("/api/businesses/{businessId}/catalogs/{catalogId}/categories/{categoryId}/items/{itemId}",
                        business.getId(), catalog.getId(), category.getId(), item.getId())
                        .contentType("application/json")
                        .content("""
                                {
                                  "unit": null,
                                  "promotionalPrice": null
                                }
                                """)
                        .with(SecurityMockMvcRequestPostProcessors.authentication(ownerAuthentication)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unit").doesNotExist())
                .andExpect(jsonPath("$.promotionalPrice").doesNotExist())
                .andExpect(jsonPath("$.name").value("Item to update"));
    }
}
