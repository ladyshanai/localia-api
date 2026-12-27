package com.localia.api.order;

import com.jayway.jsonpath.JsonPath;
import com.localia.api.business.entity.Business;
import com.localia.api.business.repository.BusinessRepository;
import com.localia.api.category.entity.Category;
import com.localia.api.item.entity.Item;
import com.localia.api.item.entity.ItemOption;
import com.localia.api.item.entity.ItemOptionGroup;
import com.localia.api.payment.entity.PaymentAccount;
import com.localia.api.table.entity.DiningTable;
import com.localia.api.user.entity.User;
import com.localia.api.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class OrderIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private BusinessRepository businessRepository;
    @Autowired
    private EntityManager entityManager;

    private MockMvc mockMvc;
    private User owner;
    private Business business;
    private DiningTable table;
    private PaymentAccount account;
    /** 12.000, en promoción a 10.000. Tamaño obligatorio y hasta dos agregados. */
    private Item pizza;
    private Item soda;
    private ItemOption small;
    private ItemOption large;
    private ItemOption ham;
    private ItemOption olives;
    private ItemOption egg;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();

        owner = new User();
        owner.setGoogleSub("order-owner");
        owner.setEmail("order-owner@example.com");
        owner.setName("Dueño");
        owner.setActive(true);
        userRepository.save(owner);

        business = createBusiness("order-business");
        table = createTable(business, "Mesa 4");
        Category category = createCategory(business);

        pizza = createItem(category, "Muzzarella", "12000", "10000");
        ItemOptionGroup size = addGroup(pizza, "Tamaño", 1, 1);
        small = addOption(size, "Chica", "0");
        large = addOption(size, "Grande", "4000");
        ItemOptionGroup extras = addGroup(pizza, "Agregados", 0, 2);
        ham = addOption(extras, "Jamón", "1500.50");
        olives = addOption(extras, "Aceitunas", "800.25");
        egg = addOption(extras, "Huevo", "700");
        soda = createItem(category, "Gaseosa", "2500", null);
        entityManager.persist(pizza);
        entityManager.persist(soda);

        account = new PaymentAccount("order-account");
        account.authorize("cifrado", null, OffsetDateTime.now().plusDays(180));
        entityManager.persist(account);
        business.connect(account);
        entityManager.flush();
    }

    @Test
    void ordering_requiresAUsableMercadoPagoAccount() throws Exception {
        getTable().andExpect(jsonPath("$.acceptsOrders").value(true));

        entityManager.find(PaymentAccount.class, account.getId()).revoke();
        getTable().andExpect(jsonPath("$.acceptsOrders").value(false));
        order(UUID.randomUUID(), "2500", line(soda, 1))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("todavía no recibe pedidos")));

        entityManager.find(Business.class, business.getId()).disconnectPayments();
        getTable().andExpect(jsonPath("$.acceptsOrders").value(false));
        order(UUID.randomUUID(), "2500", line(soda, 1)).andExpect(status().isConflict());
        assertThat(countOrders()).isZero();
    }

    @Test
    void unpaidOrders_areLimitedPerTable() throws Exception {
        for (int i = 0; i < 15; i++) {
            order(UUID.randomUUID(), "2500", line(soda, 1)).andExpect(status().isCreated());
        }
        order(UUID.randomUUID(), "2500", line(soda, 1))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("demasiados pedidos sin pagar")));

        table = createTable(entityManager.find(Business.class, business.getId()), "Mesa 5");
        order(UUID.randomUUID(), "2500", line(soda, 1)).andExpect(status().isCreated());
    }

    @Test
    void quote_usesPromotionExtrasAndQuantity() throws Exception {
        // (10000 + 4000 + 1500,50 + 800,25) x 3 + 2500 x 2
        quote(line(pizza, 3, large, ham, olives), line(soda, 2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].unitPrice").value(16300.75))
                .andExpect(jsonPath("$.lines[0].total").value(48902.25))
                .andExpect(jsonPath("$.lines[0].problem").value(nullValue()))
                .andExpect(jsonPath("$.lines[1].total").value(5000.0))
                .andExpect(jsonPath("$.total").value(53902.25));
    }

    @Test
    void quote_withoutPromotion_usesRegularPrice() throws Exception {
        pizza.setPromotionalPrice(null);
        quote(line(pizza, 1, small)).andExpect(jsonPath("$.total").value(12000.0));
    }

    @Test
    void quote_explainsEachProblem_andAddsOnlyTheRest() throws Exception {
        soda.setAvailable(false);
        olives.setAvailable(false);

        quote(
                line(soda, 1),
                line(pizza, 1, small, olives),
                line(pizza, 1),
                line(pizza, 1, small, large),
                line(pizza, 1, small, ham)
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].problem").value("Ya no está disponible."))
                .andExpect(jsonPath("$.lines[1].problem").value("\"Aceitunas\" ya no está disponible."))
                .andExpect(jsonPath("$.lines[2].problem").value("Revisá lo que elegiste en \"Tamaño\"."))
                .andExpect(jsonPath("$.lines[3].problem").value("Revisá lo que elegiste en \"Tamaño\"."))
                .andExpect(jsonPath("$.lines[4].problem").value(nullValue()))
                .andExpect(jsonPath("$.total").value(11500.5));
    }

    @Test
    void quote_rejectsTooManyExtras_andOptionsOfAnotherItem() throws Exception {
        quote(line(pizza, 1, small, ham, olives, egg), line(soda, 1, ham))
                .andExpect(jsonPath("$.lines[0].problem").value("Revisá lo que elegiste en \"Agregados\"."))
                .andExpect(jsonPath("$.lines[1].problem").value("Sus opciones cambiaron."))
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void repeatedOption_isChargedOnce() throws Exception {
        quote(line(pizza, 1, small, ham, ham)).andExpect(jsonPath("$.total").value(11500.5));
    }

    @Test
    void quote_rejectsItemsOfAnotherBusiness_andDeletedOnes() throws Exception {
        Item foreign = createItem(createCategory(createBusiness("other-orders")), "Ajeno", "1", null);
        entityManager.persist(foreign);
        soda.setActive(false);

        quote(line(foreign, 1), line(soda, 1))
                .andExpect(jsonPath("$.lines[0].problem").isNotEmpty())
                .andExpect(jsonPath("$.lines[1].problem").isNotEmpty());

        entityManager.find(Item.class, pizza.getId()).getCategory().setActive(false);
        quote(line(pizza, 1, small)).andExpect(jsonPath("$.lines[0].problem").isNotEmpty());
    }

    @Test
    void invalidRequests_areRejected() throws Exception {
        quote().andExpect(status().isBadRequest());
        quote(line(soda, 0)).andExpect(status().isBadRequest());
        quote(line(soda, -1)).andExpect(status().isBadRequest());
        quote(line(soda, 100)).andExpect(status().isBadRequest());
        quote("{\"itemId\":1,\"quantity\":1}").andExpect(status().isBadRequest());
        quote("null").andExpect(status().isBadRequest());
        quote("{\"itemId\":1,\"optionIds\":[],\"quantity\":1,\"note\":\"%s\"}".formatted("x".repeat(201)))
                .andExpect(status().isBadRequest());
        order(UUID.randomUUID(), null, line(soda, 1)).andExpect(status().isBadRequest());
    }

    @Test
    void createOrder_savesACopy_thatDoesNotChangeWithTheMenu() throws Exception {
        String note = "{\"itemId\":%d,\"optionIds\":[%d,%d],\"quantity\":2,\"note\":\"  Sin orégano \"}"
                .formatted(pizza.getId(), ham.getId(), large.getId());
        String created = body(order(UUID.randomUUID(), "31001", note)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT")));

        pizza = entityManager.find(Item.class, pizza.getId());
        pizza.setName("Otra");
        pizza.setPrice(new BigDecimal("99999"));
        pizza.setPromotionalPrice(null);
        pizza.getOptionGroups().clear();
        table = entityManager.find(DiningTable.class, table.getId());
        table.rename("Patio");

        getOrder(JsonPath.read(created, "$.code"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.businessName").value("order-business"))
                .andExpect(jsonPath("$.tableName").value("Mesa 4"))
                .andExpect(jsonPath("$.total").value(31001.0))
                .andExpect(jsonPath("$.lines[0].name").value("Muzzarella"))
                .andExpect(jsonPath("$.lines[0].options", contains("Grande", "Jamón")))
                .andExpect(jsonPath("$.lines[0].note").value("Sin orégano"))
                .andExpect(jsonPath("$.lines[0].quantity").value(2))
                .andExpect(jsonPath("$.lines[0].unitPrice").value(15500.5));
    }

    @Test
    void createOrder_ignoresTheBrowserPrice() throws Exception {
        order(UUID.randomUUID(), "1", line(pizza, 1, small))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("precios cambiaron")));
        assertThat(countOrders()).isZero();
    }

    @Test
    void createOrder_withAProblem_savesNothing() throws Exception {
        soda.setAvailable(false);
        order(UUID.randomUUID(), "10000", line(pizza, 1, small), line(soda, 1))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Gaseosa: Ya no está disponible."));
        assertThat(countOrders()).isZero();
    }

    @Test
    void createOrder_rejectsZeroTotal() throws Exception {
        soda.setPrice(BigDecimal.ZERO);
        order(UUID.randomUUID(), "0", line(soda, 1)).andExpect(status().isConflict());
    }

    @Test
    void repeatedRequest_returnsTheSameOrder() throws Exception {
        UUID requestId = UUID.randomUUID();
        String first = body(order(requestId, "2500", line(soda, 1)).andExpect(status().isCreated()));
        String second = body(order(requestId, "2500", line(soda, 1)).andExpect(status().isCreated()));

        assertThat(JsonPath.<String>read(second, "$.code")).isEqualTo(JsonPath.read(first, "$.code"));
        assertThat(countOrders()).isEqualTo(1);

        table = createTable(business, "Mesa 5");
        order(requestId, "2500", line(soda, 1)).andExpect(status().isConflict());
    }

    @Test
    void ordering_requiresAValidTable_andAPublishedMenu() throws Exception {
        String code = table.getCode();
        business.setPublished(false);
        quote(line(soda, 1)).andExpect(status().isNotFound());
        order(UUID.randomUUID(), "2500", line(soda, 1)).andExpect(status().isNotFound());

        entityManager.find(Business.class, business.getId()).setPublished(true);
        quote(line(soda, 1)).andExpect(status().isOk());

        entityManager.find(DiningTable.class, table.getId()).renewCode();
        assertThat(table.getCode()).isEqualTo(code);
        quote(line(soda, 1)).andExpect(status().isNotFound());
        getOrder("no-existe").andExpect(status().isNotFound());
    }

    private String line(Item item, int quantity, ItemOption... options) {
        return "{\"itemId\":%d,\"quantity\":%d,\"optionIds\":[%s]}".formatted(
                item.getId(),
                quantity,
                Arrays.stream(options).map(option -> option.getId().toString()).collect(Collectors.joining(","))
        );
    }

    private ResultActions quote(String... lines) throws Exception {
        return send("quote", "{\"lines\":[%s]}".formatted(String.join(",", lines)));
    }

    private ResultActions order(UUID requestId, String expectedTotal, String... lines) throws Exception {
        return send("orders", "{\"requestId\":\"%s\",\"expectedTotal\":%s,\"lines\":[%s]}"
                .formatted(requestId, expectedTotal, String.join(",", lines)));
    }

    /** Vacía la sesión de base antes de cada pedido, para leer siempre lo que quedó guardado. */
    private ResultActions send(String action, String body) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return mockMvc.perform(post("/api/public/tables/{code}/" + action, table.getCode())
                .contentType("application/json")
                .content(body));
    }

    private ResultActions getOrder(String code) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return mockMvc.perform(get("/api/public/orders/{code}", code));
    }

    private ResultActions getTable() throws Exception {
        entityManager.flush();
        entityManager.clear();
        return mockMvc.perform(get("/api/public/tables/{code}", table.getCode()));
    }

    private long countOrders() {
        return entityManager.createQuery("select count(o) from CustomerOrder o", Long.class).getSingleResult();
    }

    private String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private Business createBusiness(String slug) {
        Business created = new Business();
        created.setOwner(owner);
        created.setName(slug);
        created.setSlug(slug);
        created.setActive(true);
        created.setPublished(true);
        return businessRepository.save(created);
    }

    private DiningTable createTable(Business tableBusiness, String name) {
        DiningTable created = new DiningTable(tableBusiness, name);
        entityManager.persist(created);
        return created;
    }

    private Category createCategory(Business categoryBusiness) {
        Category category = new Category();
        category.setBusiness(categoryBusiness);
        category.setName("Todo");
        category.setActive(true);
        entityManager.persist(category);
        return category;
    }

    private Item createItem(Category category, String name, String price, String promotionalPrice) {
        Item item = new Item();
        item.setCategory(category);
        item.setName(name);
        item.setPrice(new BigDecimal(price));
        item.setPromotionalPrice(promotionalPrice == null ? null : new BigDecimal(promotionalPrice));
        return item;
    }

    private ItemOptionGroup addGroup(Item item, String name, int min, int max) {
        ItemOptionGroup group = new ItemOptionGroup(item);
        group.setName(name);
        group.setMinSelections(min);
        group.setMaxSelections(max);
        group.setDisplayOrder(item.getOptionGroups().size());
        item.getOptionGroups().add(group);
        return group;
    }

    private ItemOption addOption(ItemOptionGroup group, String name, String price) {
        ItemOption option = new ItemOption(group);
        option.setName(name);
        option.setAdditionalPrice(new BigDecimal(price));
        option.setAvailable(true);
        option.setDisplayOrder(group.getOptions().size());
        group.getOptions().add(option);
        return option;
    }
}
