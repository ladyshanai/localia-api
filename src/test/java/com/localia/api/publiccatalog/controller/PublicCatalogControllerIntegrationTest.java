package com.localia.api.publiccatalog.controller;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class PublicCatalogControllerIntegrationTest {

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
    private Item activeAvailableItem;
    private Item activeUnavailableItem;
    private Item inactiveItem;
    private Item otherCatalogItem;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();

        User owner = new User();
        owner.setGoogleSub("google-sub-owner");
        owner.setEmail("owner@example.com");
        owner.setName("Owner");
        owner.setActive(true);
        userRepository.save(owner);

        business = new Business();
        business.setOwner(owner);
        business.setName("Localia Business");
        business.setSlug("localia-business");
        business.setPublished(true);
        business.setActive(true);
        businessRepository.save(business);

        catalog = new Catalog();
        catalog.setBusiness(business);
        catalog.setName("Catalog principal");
        catalog.setCurrency("ARS");
        catalog.setActive(true);
        catalogRepository.save(catalog);

        Catalog otherCatalog = new Catalog();
        otherCatalog.setBusiness(business);
        otherCatalog.setName("Catalog secundario");
        otherCatalog.setCurrency("ARS");
        otherCatalog.setActive(true);
        catalogRepository.save(otherCatalog);

        Category category = new Category();
        category.setCatalog(catalog);
        category.setName("Categoria principal");
        category.setDisplayOrder(1);
        category.setActive(true);
        categoryRepository.save(category);

        Category otherCategory = new Category();
        otherCategory.setCatalog(otherCatalog);
        otherCategory.setName("Categoria secundaria");
        otherCategory.setDisplayOrder(1);
        otherCategory.setActive(true);
        categoryRepository.save(otherCategory);

        activeAvailableItem = createItem(category, true, true, "Item activo disponible");
        activeUnavailableItem = createItem(category, false, true, "Item activo no disponible");
        inactiveItem = createItem(category, true, false, "Item inactivo");
        otherCatalogItem = createItem(otherCategory, true, true, "Item otro catalogo");
    }

    @Test
    void getPublicItem_returns200_whenItemIsActiveAndAvailable() throws Exception {
        mockMvc.perform(get(
                        "/api/public/businesses/{businessSlug}/catalogs/{catalogId}/items/{itemId}",
                        business.getSlug(),
                        catalog.getId(),
                        activeAvailableItem.getId()
                ))
                .andExpect(status().isOk());
    }

    @Test
    void getPublicItem_returns200_whenItemIsActiveAndAvailableFalse() throws Exception {
        mockMvc.perform(get(
                        "/api/public/businesses/{businessSlug}/catalogs/{catalogId}/items/{itemId}",
                        business.getSlug(),
                        catalog.getId(),
                        activeUnavailableItem.getId()
                ))
                .andExpect(status().isOk());
    }

    @Test
    void getPublicItem_returns404_whenItemIsInactive() throws Exception {
        mockMvc.perform(get(
                        "/api/public/businesses/{businessSlug}/catalogs/{catalogId}/items/{itemId}",
                        business.getSlug(),
                        catalog.getId(),
                        inactiveItem.getId()
                ))
                .andExpect(status().isNotFound());
    }

    @Test
    void getPublicItem_returns404_whenItemBelongsToAnotherCatalog() throws Exception {
        mockMvc.perform(get(
                        "/api/public/businesses/{businessSlug}/catalogs/{catalogId}/items/{itemId}",
                        business.getSlug(),
                        catalog.getId(),
                        otherCatalogItem.getId()
                ))
                .andExpect(status().isNotFound());
    }

    private Item createItem(Category category, boolean available, boolean active, String name) {
        Item item = new Item();
        item.setCategory(category);
        item.setName(name);
        item.setDescription("descripcion");
        item.setPrice(new BigDecimal("100.00"));
        item.setAvailable(available);
        item.setActive(active);
        item.setDisplayOrder(1);
        return itemRepository.save(item);
    }
}
