package com.localia.api.menu;

import com.jayway.jsonpath.JsonPath;
import com.localia.api.business.entity.Business;
import com.localia.api.business.repository.BusinessRepository;
import com.localia.api.team.entity.BusinessMember;
import com.localia.api.team.entity.BusinessRole;
import com.localia.api.team.repository.BusinessMemberRepository;
import com.localia.api.user.entity.User;
import com.localia.api.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class MenuIntegrationTest {

    private static final String OPTIONS = """
            [
              {"name": "Tamaño", "minSelections": 1, "maxSelections": 1, "options": [
                {"name": "Chica", "additionalPrice": 0, "available": true},
                {"name": "Grande", "additionalPrice": 4000, "available": true}
              ]},
              {"name": "Agregados", "minSelections": 0, "maxSelections": 2, "options": [
                {"name": "Jamón", "additionalPrice": 1500.50, "available": true},
                {"name": "Morrón", "additionalPrice": 900, "available": false}
              ]}
            ]
            """;

    @Autowired
    private WebApplicationContext webApplicationContext;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private BusinessRepository businessRepository;
    @Autowired
    private BusinessMemberRepository memberRepository;
    @Autowired
    private EntityManager entityManager;

    private MockMvc mockMvc;
    private User owner;
    private Business business;
    private String categories;
    private String items;
    private final String publicMenu = "/api/public/businesses/menu-business";

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();

        owner = new User();
        owner.setGoogleSub("menu-owner");
        owner.setEmail("menu-owner@example.com");
        owner.setName("Dueño");
        owner.setActive(true);
        userRepository.save(owner);

        business = createBusiness("menu-business");
        categories = "/api/businesses/" + business.getId() + "/categories";
        items = categories + "/" + createCategory("Pizzas") + "/items";
    }

    @Test
    void createItem_withOptions_returnsThemInOrder() throws Exception {
        send(HttpMethod.POST, items, item("Muzzarella", OPTIONS))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.optionGroups[*].name", contains("Tamaño", "Agregados")))
                .andExpect(jsonPath("$.optionGroups[0].id").isNumber())
                .andExpect(jsonPath("$.optionGroups[0].options[*].name", contains("Chica", "Grande")))
                .andExpect(jsonPath("$.optionGroups[1].maxSelections").value(2))
                .andExpect(jsonPath("$.optionGroups[1].options[0].additionalPrice").value(1500.50));
    }

    @Test
    void updateItem_withoutOptions_keepsThem() throws Exception {
        String path = items + "/" + createItem("Muzzarella", OPTIONS);

        send(HttpMethod.PUT, path, "{\"name\":\"Muzza\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Muzza"))
                .andExpect(jsonPath("$.optionGroups", hasSize(2)));
    }

    @Test
    void updateItem_keepsIds_addsNew_reordersAndRemovesMissing() throws Exception {
        String path = items + "/" + createItem("Muzzarella", OPTIONS);
        String before = body(send(HttpMethod.GET, path, null));
        int sizeId = JsonPath.read(before, "$.optionGroups[0].id");
        int bigId = JsonPath.read(before, "$.optionGroups[0].options[1].id");

        send(HttpMethod.PUT, path, """
                {"optionGroups": [
                  {"name": "Masa", "minSelections": 0, "maxSelections": 1, "options": [
                    {"name": "Fina", "additionalPrice": 0, "available": true}
                  ]},
                  {"id": %d, "name": "Tamaño", "minSelections": 1, "maxSelections": 1, "options": [
                    {"id": %d, "name": "Familiar", "additionalPrice": 5000, "available": true}
                  ]}
                ]}
                """.formatted(sizeId, bigId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.optionGroups[0].id").isNumber());

        String after = body(send(HttpMethod.GET, path, null));
        assertThat(JsonPath.<List<String>>read(after, "$.optionGroups[*].name")).containsExactly("Masa", "Tamaño");
        assertThat(JsonPath.<Integer>read(after, "$.optionGroups[1].id")).isEqualTo(sizeId);
        assertThat(JsonPath.<List<Integer>>read(after, "$.optionGroups[1].options[*].id")).containsExactly(bigId);
        assertThat(JsonPath.<String>read(after, "$.optionGroups[1].options[0].name")).isEqualTo("Familiar");

        send(HttpMethod.PUT, path, "{\"optionGroups\": []}")
                .andExpect(jsonPath("$.optionGroups", hasSize(0)));
        entityManager.flush();
        assertThat(entityManager.createQuery("select count(o) from ItemOption o", Long.class).getSingleResult())
                .isZero();
    }

    @Test
    void options_rejectInvalidValues() throws Exception {
        String option = "{\"name\":\"A\",\"additionalPrice\":0,\"available\":true}";

        badRequest(group(2, 1, option + "," + option));
        badRequest(group(0, 2, option));
        badRequest(group(0, 0, option));
        badRequest(group(-1, 1, option));
        badRequest(group(0, 1, ""));
        badRequest(group(0, 1, "{\"name\":\"A\",\"additionalPrice\":-1,\"available\":true}"));
        badRequest(group(0, 1, "{\"name\":\" \",\"additionalPrice\":0,\"available\":true}"));
        badRequest(group(0, 1, "{\"name\":\"A\",\"available\":true}"));
    }

    @Test
    void updateItem_rejectsOptionsOfAnotherItem() throws Exception {
        Long other = createItem("Napolitana", OPTIONS);
        int foreignId = JsonPath.read(body(send(HttpMethod.GET, items + "/" + other, null)), "$.optionGroups[0].id");
        String path = items + "/" + createItem("Muzzarella", OPTIONS);

        send(HttpMethod.PUT, path, """
                {"optionGroups": [{"id": %d, "name": "X", "minSelections": 0, "maxSelections": 1, "options": [
                  {"name": "A", "additionalPrice": 0, "available": true}
                ]}]}
                """.formatted(foreignId))
                .andExpect(status().isBadRequest());
    }

    @Test
    void promotionalPrice_mustBeLowerThanPrice() throws Exception {
        send(HttpMethod.POST, items, "{\"name\":\"X\",\"price\":100,\"promotionalPrice\":100}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void publish_requiresCategoryAndItem() throws Exception {
        String publication = "/api/businesses/" + business.getId() + "/publication";
        business.setPublished(false);

        send(HttpMethod.PATCH, publication, "{\"published\":true}").andExpect(status().isBadRequest());
        createItem("Muzzarella", "[]");
        send(HttpMethod.PATCH, publication, "{\"published\":true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(true));
    }

    @Test
    void publicMenu_showsCategoriesItemsAndOptions() throws Exception {
        createItem("Muzzarella", OPTIONS);
        Long deleted = createItem("Vieja", "[]");
        send(HttpMethod.DELETE, items + "/" + deleted, null).andExpect(status().isNoContent());
        createCategory("Vacía");

        send(null, HttpMethod.GET, publicMenu, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.business.name").value("menu-business"))
                .andExpect(jsonPath("$.categories[*].name", contains("Pizzas")))
                .andExpect(jsonPath("$.categories[0].items[*].name", contains("Muzzarella")))
                .andExpect(jsonPath("$.categories[0].items[0].optionGroups[1].options[1].available").value(false));
    }

    @Test
    void publicMenu_isHidden_whenBusinessIsNotPublished() throws Exception {
        Long id = createItem("Muzzarella", "[]");
        business.setPublished(false);

        send(null, HttpMethod.GET, publicMenu, null).andExpect(status().isNotFound());
        send(null, HttpMethod.GET, publicMenu + "/items/" + id, null).andExpect(status().isNotFound());
    }

    @Test
    void publicItem_includesUnavailable_butNotDeletedNorForeign() throws Exception {
        Long unavailable = createItem("Agotada", OPTIONS);
        send(HttpMethod.PATCH, items + "/" + unavailable + "/availability", "{\"available\":false}");
        send(null, HttpMethod.GET, publicMenu + "/items/" + unavailable, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.item.available").value(false))
                .andExpect(jsonPath("$.item.optionGroups", hasSize(2)));

        createBusiness("other-menu");
        send(null, HttpMethod.GET, "/api/public/businesses/other-menu/items/" + unavailable, null)
                .andExpect(status().isNotFound());

        send(HttpMethod.DELETE, items + "/" + unavailable, null);
        send(null, HttpMethod.GET, publicMenu + "/items/" + unavailable, null).andExpect(status().isNotFound());
    }

    @Test
    void deleteCategory_hidesItAndItsItems() throws Exception {
        Long id = createItem("Muzzarella", "[]");
        String category = items.substring(0, items.lastIndexOf("/items"));

        send(HttpMethod.DELETE, category, null).andExpect(status().isNoContent());

        send(HttpMethod.GET, categories, null).andExpect(jsonPath("$", hasSize(0)));
        send(HttpMethod.GET, items, null).andExpect(status().isNotFound());
        send(null, HttpMethod.GET, publicMenu, null).andExpect(jsonPath("$.categories", hasSize(0)));
        send(null, HttpMethod.GET, publicMenu + "/items/" + id, null).andExpect(status().isNotFound());
    }

    private void badRequest(String groups) throws Exception {
        send(HttpMethod.POST, items, item("X", groups)).andExpect(status().isBadRequest());
    }

    private String group(int min, int max, String options) {
        return "[{\"name\":\"G\",\"minSelections\":%d,\"maxSelections\":%d,\"options\":[%s]}]"
                .formatted(min, max, options);
    }

    private String item(String name, String groups) {
        return "{\"name\":\"%s\",\"price\":12000,\"optionGroups\":%s}".formatted(name, groups);
    }

    private Long createCategory(String name) throws Exception {
        return idOf(send(HttpMethod.POST, categories, "{\"name\":\"" + name + "\"}"));
    }

    private Long createItem(String name, String groups) throws Exception {
        return idOf(send(HttpMethod.POST, items, item(name, groups)));
    }

    private Long idOf(ResultActions result) throws Exception {
        result.andExpect(status().isCreated());
        return JsonPath.<Integer>read(body(result), "$.id").longValue();
    }

    private String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ResultActions send(HttpMethod method, String path, String body) throws Exception {
        return send(owner, method, path, body);
    }

    /** Vacía la sesión de base antes de cada pedido, para leer siempre lo que quedó guardado. */
    private ResultActions send(User user, HttpMethod method, String path, String body) throws Exception {
        entityManager.flush();
        entityManager.clear();
        var builder = request(method, path);
        if (user != null) {
            builder.with(authentication(
                    new UsernamePasswordAuthenticationToken(user, null, Collections.emptyList())
            ));
        }
        if (body != null) {
            builder.contentType("application/json").content(body);
        }
        ResultActions result = mockMvc.perform(builder);
        business = entityManager.find(Business.class, business.getId());
        return result;
    }

    private Business createBusiness(String slug) {
        Business created = new Business();
        created.setOwner(owner);
        created.setName(slug);
        created.setSlug(slug);
        created.setActive(true);
        created.setPublished(true);
        businessRepository.save(created);
        memberRepository.save(new BusinessMember(created, owner, BusinessRole.OWNER));
        return created;
    }
}
