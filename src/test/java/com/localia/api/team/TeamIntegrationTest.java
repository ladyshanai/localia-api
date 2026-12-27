package com.localia.api.team;

import com.localia.api.auth.google.GoogleTokenVerifierService;
import com.localia.api.auth.google.GoogleUserInfo;
import com.localia.api.business.entity.Business;
import com.localia.api.business.repository.BusinessRepository;
import com.localia.api.category.entity.Category;
import com.localia.api.category.repository.CategoryRepository;
import com.localia.api.item.entity.Item;
import com.localia.api.item.repository.ItemRepository;
import com.localia.api.team.entity.BusinessMember;
import com.localia.api.team.entity.BusinessRole;
import com.localia.api.team.repository.BusinessInvitationRepository;
import com.localia.api.team.repository.BusinessMemberRepository;
import com.localia.api.user.entity.User;
import com.localia.api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class TeamIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private BusinessRepository businessRepository;
    @Autowired
    private BusinessMemberRepository memberRepository;
    @Autowired
    private BusinessInvitationRepository invitationRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private ItemRepository itemRepository;

    @MockitoBean
    private GoogleTokenVerifierService googleTokenVerifierService;

    private MockMvc mockMvc;
    private User owner;
    private User employee;
    private User stranger;
    private Business business;
    private BusinessMember ownerMember;
    private BusinessMember employeeMember;
    private String team;
    private String menu;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();

        owner = createUser("owner");
        employee = createUser("employee");
        stranger = createUser("stranger");

        business = createBusiness(owner, "team-business");
        ownerMember = memberRepository.save(new BusinessMember(business, owner, BusinessRole.OWNER));
        employeeMember = memberRepository.save(new BusinessMember(business, employee, BusinessRole.EMPLOYEE));
        team = "/api/businesses/" + business.getId() + "/team";

        Category category = new Category();
        category.setBusiness(business);
        category.setName("Pizzas");
        category.setActive(true);
        categoryRepository.save(category);

        Item item = new Item();
        item.setCategory(category);
        item.setName("Muzzarella");
        item.setPrice(new BigDecimal("100.00"));
        item.setActive(true);
        item.setAvailable(true);
        itemRepository.save(item);

        menu = "/api/businesses/" + business.getId()
                + "/categories/" + category.getId() + "/items/" + item.getId();
    }

    @Test
    void createBusiness_makesCreatorOwner() throws Exception {
        call(stranger, HttpMethod.POST, "/api/businesses", "{\"name\":\"Nuevo\",\"businessType\":\"Bar\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("OWNER"));

        call(stranger, HttpMethod.GET, "/api/businesses", null)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].role").value("OWNER"));
    }

    @Test
    void sameUser_hasADifferentRoleInEachBusiness() throws Exception {
        Business own = createBusiness(employee, "employee-business");
        memberRepository.save(new BusinessMember(own, employee, BusinessRole.OWNER));

        call(employee, HttpMethod.GET, "/api/businesses", null)
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].role").value("EMPLOYEE"))
                .andExpect(jsonPath("$[1].role").value("OWNER"));
    }

    @Test
    void employee_canReadMenuAndChangeAvailability() throws Exception {
        call(employee, HttpMethod.GET, menu, null).andExpect(status().isOk());
        call(employee, HttpMethod.PATCH, menu + "/availability", "{\"available\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void employee_cannotDoOwnerActions() throws Exception {
        String base = "/api/businesses/" + business.getId();
        String category = menu.substring(0, menu.indexOf("/items"));
        String item = "{\"name\":\"X\",\"price\":1}";

        forbidden(HttpMethod.PUT, base, "{\"name\":\"Otro\"}");
        forbidden(HttpMethod.PATCH, base + "/publication", "{\"published\":false}");
        forbidden(HttpMethod.POST, base + "/categories", "{\"name\":\"X\"}");
        forbidden(HttpMethod.PUT, category, "{\"name\":\"X\"}");
        forbidden(HttpMethod.DELETE, category, null);
        forbidden(HttpMethod.POST, category + "/items", item);
        forbidden(HttpMethod.PUT, menu, item);
        forbidden(HttpMethod.PATCH, menu + "/featured", "{\"featured\":true}");
        forbidden(HttpMethod.DELETE, menu, null);
        forbidden(HttpMethod.GET, team, null);
        forbidden(HttpMethod.POST, team + "/invitations", invitation("x@example.com", "OWNER"));
        forbidden(HttpMethod.PATCH, team + "/members/" + employeeMember.getId(), "{\"role\":\"OWNER\"}");
        forbidden(HttpMethod.DELETE, team + "/members/" + ownerMember.getId(), null);
    }

    @Test
    void stranger_getsNotFound() throws Exception {
        call(stranger, HttpMethod.GET, "/api/businesses/" + business.getId(), null).andExpect(status().isNotFound());
        call(stranger, HttpMethod.GET, menu, null).andExpect(status().isNotFound());
        call(stranger, HttpMethod.GET, team, null).andExpect(status().isNotFound());
        call(stranger, HttpMethod.PATCH, menu + "/availability", "{\"available\":false}")
                .andExpect(status().isNotFound());
    }

    @Test
    void invite_existingUser_joinsImmediately() throws Exception {
        call(owner, HttpMethod.POST, team + "/invitations", invitation("STRANGER@example.com", "EMPLOYEE"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.members", hasSize(3)))
                .andExpect(jsonPath("$.invitations", hasSize(0)));

        call(stranger, HttpMethod.GET, menu, null).andExpect(status().isOk());
    }

    @Test
    void invite_newUser_joinsOnFirstLogin() throws Exception {
        call(owner, HttpMethod.POST, team + "/invitations", invitation("Nuevo@Example.com", "EMPLOYEE"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.members", hasSize(2)))
                .andExpect(jsonPath("$.invitations[0].email").value("nuevo@example.com"));

        when(googleTokenVerifierService.verify("credencial"))
                .thenReturn(new GoogleUserInfo("sub-nuevo", "nuevo@example.com", true, "Nuevo", null));

        call(null, HttpMethod.POST, "/api/auth/google", "{\"credential\":\"credencial\"}")
                .andExpect(status().isOk());

        User joined = userRepository.findByEmailIgnoreCase("nuevo@example.com").orElseThrow();
        assertThat(memberRepository.findByBusinessIdAndUserId(business.getId(), joined.getId()))
                .get().extracting(BusinessMember::getRole).isEqualTo(BusinessRole.EMPLOYEE);
        assertThat(invitationRepository.findAllByEmail("nuevo@example.com")).isEmpty();

        // Si el dueño lo quita, volver a entrar no le devuelve el acceso.
        Long memberId = memberRepository.findByBusinessIdAndUserId(business.getId(), joined.getId())
                .orElseThrow().getId();
        call(owner, HttpMethod.DELETE, team + "/members/" + memberId, null).andExpect(status().isNoContent());
        call(null, HttpMethod.POST, "/api/auth/google", "{\"credential\":\"credencial\"}")
                .andExpect(status().isOk());
        call(joined, HttpMethod.GET, menu, null).andExpect(status().isNotFound());
    }

    @Test
    void invite_rejectsDuplicatesAndInvalidEmail() throws Exception {
        String path = team + "/invitations";
        call(owner, HttpMethod.POST, path, invitation("employee@example.com", "OWNER"))
                .andExpect(status().isConflict());
        call(owner, HttpMethod.POST, path, invitation("nuevo@example.com", "OWNER"))
                .andExpect(status().isCreated());
        call(owner, HttpMethod.POST, path, invitation("nuevo@example.com", "OWNER"))
                .andExpect(status().isConflict());
        call(owner, HttpMethod.POST, path, invitation("no-es-email", "OWNER"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancelInvitation_removesIt() throws Exception {
        call(owner, HttpMethod.POST, team + "/invitations", invitation("nuevo@example.com", "EMPLOYEE"));
        Long id = invitationRepository.findAllByEmail("nuevo@example.com").getFirst().getId();

        call(owner, HttpMethod.DELETE, team + "/invitations/" + id, null).andExpect(status().isNoContent());
        call(owner, HttpMethod.GET, team, null).andExpect(jsonPath("$.invitations", hasSize(0)));
    }

    @Test
    void roleChangeAndRemoval_applyImmediately() throws Exception {
        String member = team + "/members/" + employeeMember.getId();

        call(owner, HttpMethod.PATCH, member, "{\"role\":\"OWNER\"}").andExpect(status().isOk());
        call(employee, HttpMethod.GET, team, null).andExpect(status().isOk());

        call(owner, HttpMethod.DELETE, member, null).andExpect(status().isNoContent());
        call(employee, HttpMethod.GET, menu, null).andExpect(status().isNotFound());
    }

    @Test
    void primaryOwner_cannotBeChangedOrRemoved() throws Exception {
        employeeMember.setRole(BusinessRole.OWNER);
        String member = team + "/members/" + ownerMember.getId();

        call(employee, HttpMethod.PATCH, member, "{\"role\":\"EMPLOYEE\"}").andExpect(status().isConflict());
        call(employee, HttpMethod.DELETE, member, null).andExpect(status().isConflict());
        call(owner, HttpMethod.DELETE, member, null).andExpect(status().isConflict());
    }

    @Test
    void owner_cannotTouchTheTeamOfAnotherBusiness() throws Exception {
        Business other = createBusiness(stranger, "other-business");
        BusinessMember otherEmployee =
                memberRepository.save(new BusinessMember(other, employee, BusinessRole.EMPLOYEE));

        call(owner, HttpMethod.DELETE, team + "/members/" + otherEmployee.getId(), null)
                .andExpect(status().isNotFound());
        assertThat(memberRepository.existsById(otherEmployee.getId())).isTrue();
    }

    private void forbidden(HttpMethod method, String path, String body) throws Exception {
        call(employee, method, path, body).andExpect(status().isForbidden());
    }

    private ResultActions call(User user, HttpMethod method, String path, String body) throws Exception {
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

    private String invitation(String email, String role) {
        return "{\"email\":\"" + email + "\",\"role\":\"" + role + "\"}";
    }

    private User createUser(String name) {
        User user = new User();
        user.setGoogleSub("team-sub-" + name);
        user.setEmail(name + "@example.com");
        user.setName(name);
        user.setActive(true);
        return userRepository.save(user);
    }

    private Business createBusiness(User creator, String slug) {
        Business created = new Business();
        created.setOwner(creator);
        created.setName(slug);
        created.setSlug(slug);
        created.setActive(true);
        return businessRepository.save(created);
    }
}
