package com.localia.api.table;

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
import java.util.stream.Collectors;
import java.util.stream.IntStream;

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
class DiningTableIntegrationTest {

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
    private User employee;
    private String tables;
    private String otherTables;
    private Long businessId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();

        owner = createUser("table-owner");
        employee = createUser("table-employee");
        Business business = createBusiness("table-business", owner);
        memberRepository.save(new BusinessMember(business, employee, BusinessRole.EMPLOYEE));
        businessId = business.getId();
        tables = "/api/businesses/" + businessId + "/tables";
        otherTables = "/api/businesses/" + createBusiness("other-tables", owner).getId() + "/tables";
    }

    @Test
    void createTables_returnsThemWithDifferentCodes() throws Exception {
        create("Mesa 1", " Mesa 2 ").andExpect(jsonPath("$[*].name", contains("Mesa 1", "Mesa 2")));

        String all = body(create("Barra").andExpect(jsonPath("$", hasSize(3))));
        List<String> codes = JsonPath.read(all, "$[*].code");
        assertThat(codes).doesNotHaveDuplicates().allMatch(code -> code.matches("[A-Za-z0-9_-]{16}"));
    }

    @Test
    void createTables_withRepeatedName_createsNone() throws Exception {
        create("Mesa 1").andExpect(status().isCreated());

        create("Mesa 2", "MESA 1")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Ya hay una mesa llamada \"MESA 1\"."));
        create("Patio", "patio").andExpect(status().isConflict());

        send(owner, HttpMethod.GET, tables, null).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void createTables_rejectsInvalidNames() throws Exception {
        create().andExpect(status().isBadRequest());
        create(" ").andExpect(status().isBadRequest());
        create("x".repeat(61)).andExpect(status().isBadRequest());
        create(IntStream.rangeClosed(1, 101).mapToObj(n -> "Mesa " + n).toArray(String[]::new))
                .andExpect(status().isBadRequest());
        send(owner, HttpMethod.POST, tables, "{}").andExpect(status().isBadRequest());
    }

    @Test
    void renameTable_keepsCode_andRejectsRepeatedName() throws Exception {
        String created = body(create("Mesa 1", "Mesa 2"));
        String path = tables + "/" + JsonPath.<Integer>read(created, "$[0].id");
        String code = JsonPath.read(created, "$[0].code");

        send(owner, HttpMethod.PUT, path, "{\"name\":\"mesa 2\"}").andExpect(status().isConflict());
        send(owner, HttpMethod.PUT, path, "{\"name\":\"MESA 1\"}").andExpect(status().isOk());
        send(owner, HttpMethod.PUT, path, "{\"name\":\"Ventana\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(code));

        scan(code).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Ventana"));
    }

    @Test
    void renewCode_disablesPreviousQr() throws Exception {
        String created = body(create("Mesa 1"));
        String oldCode = JsonPath.read(created, "$[0].code");
        String path = tables + "/" + JsonPath.<Integer>read(created, "$[0].id") + "/code";

        String newCode = JsonPath.read(
                body(send(owner, HttpMethod.POST, path, null).andExpect(status().isOk())), "$.code");

        assertThat(newCode).isNotEqualTo(oldCode);
        scan(oldCode).andExpect(status().isNotFound());
        scan(newCode).andExpect(status().isOk());
    }

    @Test
    void deleteTable_disablesQr_andFreesTheName() throws Exception {
        String created = body(create("Mesa 1"));
        String path = tables + "/" + JsonPath.<Integer>read(created, "$[0].id");

        send(owner, HttpMethod.DELETE, path, null).andExpect(status().isNoContent());

        scan(JsonPath.read(created, "$[0].code")).andExpect(status().isNotFound());
        send(owner, HttpMethod.GET, tables, null).andExpect(jsonPath("$", hasSize(0)));
        send(owner, HttpMethod.DELETE, path, null).andExpect(status().isNotFound());
        create("Mesa 1").andExpect(status().isCreated());
    }

    @Test
    void scan_followsTheBusiness_whenItsLinkChanges() throws Exception {
        String code = JsonPath.read(body(create("Mesa 1")), "$[0].code");
        scan(code)
                .andExpect(jsonPath("$.name").value("Mesa 1"))
                .andExpect(jsonPath("$.businessSlug").value("table-business"));

        entityManager.find(Business.class, businessId).setSlug("new-link");

        scan(code).andExpect(jsonPath("$.businessSlug").value("new-link"));
        scan("no-existe").andExpect(status().isNotFound());
    }

    @Test
    void onlyOwners_manageTables() throws Exception {
        String path = tables + "/" + JsonPath.<Integer>read(body(create("Mesa 1")), "$[0].id");
        String body = "{\"names\":[\"X\"]}";

        send(employee, HttpMethod.GET, tables, null).andExpect(status().isForbidden());
        send(employee, HttpMethod.POST, tables, body).andExpect(status().isForbidden());
        send(employee, HttpMethod.PUT, path, "{\"name\":\"X\"}").andExpect(status().isForbidden());
        send(employee, HttpMethod.POST, path + "/code", null).andExpect(status().isForbidden());
        send(employee, HttpMethod.DELETE, path, null).andExpect(status().isForbidden());
        send(createUser("table-stranger"), HttpMethod.GET, tables, null).andExpect(status().isNotFound());
        send(null, HttpMethod.GET, tables, null).andExpect(status().isUnauthorized());
    }

    @Test
    void tablesOfAnotherBusiness_areNotReachable() throws Exception {
        String path = otherTables + "/" + JsonPath.<Integer>read(body(create("Mesa 1")), "$[0].id");

        send(owner, HttpMethod.GET, otherTables, null).andExpect(jsonPath("$", hasSize(0)));
        send(owner, HttpMethod.PUT, path, "{\"name\":\"X\"}").andExpect(status().isNotFound());
        send(owner, HttpMethod.POST, path + "/code", null).andExpect(status().isNotFound());
        send(owner, HttpMethod.DELETE, path, null).andExpect(status().isNotFound());
        send(owner, HttpMethod.POST, otherTables, "{\"names\":[\"Mesa 1\"]}").andExpect(status().isCreated());
    }

    private ResultActions create(String... names) throws Exception {
        String list = List.of(names).stream().map(name -> "\"" + name + "\"").collect(Collectors.joining(","));
        return send(owner, HttpMethod.POST, tables, "{\"names\":[" + list + "]}");
    }

    private ResultActions scan(String code) throws Exception {
        return send(null, HttpMethod.GET, "/api/public/tables/" + code, null);
    }

    private String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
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
        return mockMvc.perform(builder);
    }

    private User createUser(String name) {
        User user = new User();
        user.setGoogleSub(name);
        user.setEmail(name + "@example.com");
        user.setName(name);
        user.setActive(true);
        return userRepository.save(user);
    }

    private Business createBusiness(String slug, User businessOwner) {
        Business business = new Business();
        business.setOwner(businessOwner);
        business.setName(slug);
        business.setSlug(slug);
        business.setActive(true);
        business.setPublished(true);
        businessRepository.save(business);
        memberRepository.save(new BusinessMember(business, businessOwner, BusinessRole.OWNER));
        return business;
    }
}
