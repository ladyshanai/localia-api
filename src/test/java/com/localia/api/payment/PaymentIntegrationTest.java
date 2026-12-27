package com.localia.api.payment;

import com.jayway.jsonpath.JsonPath;
import com.localia.api.auth.jwt.JwtService;
import com.localia.api.payment.crypto.Hmac;
import com.localia.api.payment.service.PaymentJobs;
import com.localia.api.user.entity.User;
import com.localia.api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sin transacción de prueba: lo que se comprueba es justamente qué queda guardado en cada paso. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PaymentIntegrationTest {

    private static final FakeMercadoPago MP = new FakeMercadoPago();
    private static final String WEBHOOK_SECRET = "webhook-secret";

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:payments;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000");
        registry.add("app.web-url", () -> "https://localia.test/");
        registry.add("app.mercadopago.api-url", MP::url);
        registry.add("app.mercadopago.client-id", () -> "client");
        registry.add("app.mercadopago.client-secret", () -> "secret");
        registry.add("app.mercadopago.redirect-uri", () -> "https://localia.test/mercado-pago/conexion");
        registry.add("app.mercadopago.webhook-secret", () -> WEBHOOK_SECRET);
        registry.add("app.mercadopago.encryption-key", () -> "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");
        registry.add("app.mercadopago.trial-key", () -> "trial-key");
    }

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PaymentJobs jobs;

    @Value("${local.server.port}")
    private int port;

    private MockMvc mockMvc;
    private User owner;
    private User employee;
    private long businessId;
    private String tableCode;

    @BeforeEach
    void setUp() throws Exception {
        MP.reset();
        for (String table : List.of("refund", "payment", "order_item_option", "order_item", "customer_order",
                "dining_table", "item", "category", "business_member", "business", "payment_account",
                "trial_identity", "trial_grant", "app_user")) {
            jdbc.update("DELETE FROM " + table);
        }
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();

        owner = createUser("owner");
        employee = createUser("employee");
        businessId = createBusiness(owner, "Pizzería");
        jdbc.update("INSERT INTO business_member (business_id, user_id, role, created_at) VALUES (?, ?, 'EMPLOYEE', ?)",
                businessId, employee.getId(), OffsetDateTime.now());
        tableCode = "mesa-" + businessId;
    }

    // --- Conexión y prueba ---

    @Test
    void connecting_sendsTheOwnerToMercadoPago_andStoresEncryptedTokens() throws Exception {
        String url = startConnection(owner, businessId);
        Map<String, String> params = UriComponentsBuilder.fromUriString(url).build().getQueryParams().toSingleValueMap();
        assertThat(url).startsWith("https://auth.mercadopago.com/authorization?");
        assertThat(params).containsEntry("client_id", "client").containsEntry("code_challenge_method", "S256");
        assertThat(URLDecoder.decode(params.get("redirect_uri"), StandardCharsets.UTF_8))
                .isEqualTo("https://localia.test/mercado-pago/conexion");

        finishConnection(owner, params.get("state")).andExpect(status().isOk())
                .andExpect(jsonPath("$.businessId").value(businessId));

        JsonNode exchange = MP.requests.getFirst().body();
        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256")
                .digest(exchange.path("code_verifier").asString().getBytes(StandardCharsets.UTF_8)));
        assertThat(challenge).isEqualTo(params.get("code_challenge"));
        assertThat(exchange.path("grant_type").asString()).isEqualTo("authorization_code");

        assertThat(jdbc.queryForObject("SELECT access_token FROM payment_account", String.class))
                .doesNotContain("access-100");
        settings(owner).andExpect(jsonPath("$.connected").value(true))
                .andExpect(jsonPath("$.acceptsOrders").value(true))
                .andExpect(jsonPath("$.needsReconnection").value(false))
                .andExpect(jsonPath("$.commissionPercent").value(1));
        assertThat(trialEnd()).isBetween(
                OffsetDateTime.now().plusMonths(2).minusMinutes(1), OffsetDateTime.now().plusMonths(2).plusMinutes(1));
    }

    @Test
    void connection_isOnlyForTheOwnerWhoStartedIt() throws Exception {
        mockMvc.perform(as(employee, post("/api/businesses/{id}/payment-settings/connection", businessId))
                .contentType("application/json").content("{\"acceptsCommission\":true}")).andExpect(status().isForbidden());
        settings(employee).andExpect(status().isForbidden());
        mockMvc.perform(as(owner, post("/api/businesses/{id}/payment-settings/connection", businessId))
                .contentType("application/json").content("{\"acceptsCommission\":false}")).andExpect(status().isBadRequest());

        String state = stateOf(startConnection(owner, businessId));
        finishConnection(createUser("intruder"), state).andExpect(status().isConflict());
        finishConnection(owner, "9" + state).andExpect(status().isConflict());
        finishConnection(owner, "x").andExpect(status().isConflict());
        finishConnection(owner, ".").andExpect(status().isConflict());
        assertThat(MP.requests).isEmpty();

        MP.failures.put("POST token", 400);
        finishConnection(owner, state).andExpect(status().isConflict());
        settings(owner).andExpect(jsonPath("$.connected").value(false)).andExpect(jsonPath("$.trialEndsAt").value(nullValue()));
    }

    @Test
    void trial_isSharedByTheOwnersBusinesses_andNeverRepeats() throws Exception {
        connect(owner, businessId);
        jdbc.update("UPDATE trial_grant SET ends_at = ?", OffsetDateTime.now().plusDays(10));
        OffsetDateTime end = trialEnd();

        // Otro local del mismo dueño, con otra cuenta de Mercado Pago.
        MP.accountId = "200";
        long second = createBusiness(owner, "Segundo");
        connect(owner, second);
        assertThat(count("trial_grant")).isEqualTo(1);

        // Se da de baja por completo y vuelve con otro Gmail, pero con la misma cuenta de Mercado Pago.
        jdbc.update("UPDATE business SET payment_account_id = NULL");
        User returned = createUser("returned");
        long third = createBusiness(returned, "Vuelve");
        connect(returned, third);
        assertThat(count("trial_grant")).isEqualTo(1);

        // Y ese Gmail tampoco puede estrenar otra con una cuenta nueva.
        MP.accountId = "300";
        connect(returned, third);
        assertThat(count("trial_grant")).isEqualTo(1);
        assertThat(trialEnd()).isEqualTo(end);

        // Alguien realmente nuevo sí tiene la suya.
        MP.accountId = "400";
        User another = createUser("another");
        connect(another, createBusiness(another, "Nuevo"));
        assertThat(count("trial_grant")).isEqualTo(2);
        assertThat(jdbc.queryForList("SELECT fingerprint FROM trial_identity", String.class))
                .allMatch(fingerprint -> fingerprint.matches("[0-9a-f]{64}"));
    }

    @Test
    void commission_startsWhenTheTrialEnds() throws Exception {
        connect(owner, businessId);
        checkout(createOrder());
        assertThat(MP.onlyOrder().has("marketplace_fee")).isFalse();

        jdbc.update("UPDATE trial_grant SET ends_at = ?", OffsetDateTime.now().minusSeconds(1));
        MP.orders.clear();
        jdbc.update("UPDATE payment SET mp_order_id = 'viejo'");
        checkout(createOrder());
        // 1% de 16.300,75, redondeado al centavo.
        assertThat(MP.onlyOrder().path("marketplace_fee").asString()).isEqualTo("163.01");
        assertThat(MP.onlyOrder().path("total_amount").asString()).isEqualTo("16300.75");

        // Reconectar después no reactiva la prueba.
        connect(owner, businessId);
        assertThat(count("trial_grant")).isEqualTo(1);

        jdbc.update("UPDATE business SET commission_percent = 0.5");
        MP.orders.clear();
        jdbc.update("UPDATE payment SET mp_order_id = CAST(id AS VARCHAR)");
        checkout(createOrder());
        assertThat(MP.onlyOrder().path("marketplace_fee").asString()).isEqualTo("81.50");
    }

    @Test
    void tokens_areRenewedBeforeExpiring_andFailuresWarnTheOwner() throws Exception {
        connect(owner, businessId);
        jobs.renewTokens();
        assertThat(MP.count("POST token")).isEqualTo(1);

        jdbc.update("UPDATE payment_account SET expires_at = ?", OffsetDateTime.now().plusDays(20));
        MP.failures.put("POST token", 500);
        jobs.renewTokens();
        settings(owner).andExpect(jsonPath("$.needsReconnection").value(false));

        MP.failures.clear();
        MP.refreshToken = "refresh-2";
        jobs.renewTokens();
        assertThat(MP.requests.getLast().body().path("refresh_token").asString()).isEqualTo("refresh-1");
        assertThat(jdbc.queryForObject("SELECT expires_at FROM payment_account", OffsetDateTime.class))
                .isAfter(OffsetDateTime.now().plusDays(179));

        jdbc.update("UPDATE payment_account SET expires_at = ?", OffsetDateTime.now().plusDays(20));
        MP.failures.put("POST token", 400);
        jobs.renewTokens();
        assertThat(MP.requests.getLast().body().path("refresh_token").asString()).isEqualTo("refresh-2");
        settings(owner).andExpect(jsonPath("$.needsReconnection").value(true))
                .andExpect(jsonPath("$.acceptsOrders").value(true));
    }

    @Test
    void revokedAccount_stopsReceivingOrders_untilItReconnects() throws Exception {
        connect(owner, businessId);
        MP.failures.put("GET me", 401);
        webhook("mp-connect", null, "100").andExpect(status().isOk());
        settings(owner).andExpect(jsonPath("$.acceptsOrders").value(false))
                .andExpect(jsonPath("$.needsReconnection").value(true));

        connect(owner, businessId);
        settings(owner).andExpect(jsonPath("$.acceptsOrders").value(true));

        String order = createOrder();
        MP.failures.put("POST orders", 401);
        checkoutRequest(order).andExpect(status().isBadGateway());
        settings(owner).andExpect(jsonPath("$.acceptsOrders").value(false));

        mockMvc.perform(as(owner, delete("/api/businesses/{id}/payment-settings/connection", businessId)))
                .andExpect(status().isNoContent());
        settings(owner).andExpect(jsonPath("$.connected").value(false));
    }

    // --- Pago ---

    @Test
    void order_isReceivedOnlyAfterMercadoPagoConfirms() throws Exception {
        connect(owner, businessId);
        String order = createOrder();
        String url = checkout(order);

        ObjectNode mp = MP.onlyOrder();
        assertThat(url).isEqualTo(mp.path("checkout_url").asString());
        assertThat(mp.path("items").path(0).path("title").asString()).isEqualTo("Muzzarella");
        assertThat(mp.path("config").path("online").path("success_url").asString())
                .isEqualTo("https://localia.test/mesa/" + tableCode + "/pedido/" + order);
        assertThat(mp.path("expiration_time").asString()).matches("PT1[78]\\d\\dS");
        assertThat(checkout(order)).isEqualTo(url);
        assertThat(MP.count("POST orders")).isEqualTo(1);

        orders(owner).andExpect(jsonPath("$", hasSize(0)));
        webhook("order", id(mp), "100").andExpect(status().isOk());
        assertThat(statusOf(order)).isEqualTo("PENDING_PAYMENT");

        MP.pay(mp);
        assertThat(statusOf(order)).isEqualTo("PENDING_PAYMENT");
        webhook("order", id(mp), "100").andExpect(status().isOk());
        webhook("order", id(mp), "100").andExpect(status().isOk());

        assertThat(statusOf(order)).isEqualTo("RECEIVED");
        orders(employee).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("RECEIVED"))
                .andExpect(jsonPath("$[0].needsDecision").value(false))
                .andExpect(jsonPath("$[0].paidAt").isNotEmpty())
                .andExpect(jsonPath("$[0].lines[0].name").value("Muzzarella"));
        checkoutRequest(order).andExpect(status().isConflict());

        // Una respuesta vieja no lo deshace.
        mp.put("status", "created");
        webhook("order", id(mp), "100");
        assertThat(statusOf(order)).isEqualTo("RECEIVED");
    }

    @Test
    void webhook_requiresAValidSignature() throws Exception {
        connect(owner, businessId);
        String order = createOrder();
        checkout(order);
        MP.pay(MP.onlyOrder());
        String mpId = id(MP.onlyOrder());

        for (String signature : new String[]{null, "", "ts=1", "ts=1,v1=abc", "ts=1,v1=" + sign("id:otro;request-id:r;ts:1;")}) {
            MockHttpServletRequestBuilder request = post("/api/public/mercado-pago/webhook")
                    .queryParam("data.id", mpId).header("x-request-id", "r")
                    .contentType("application/json").content("{\"type\":\"order\"}");
            if (signature != null) {
                request.header("x-signature", signature);
            }
            mockMvc.perform(request).andExpect(status().isUnauthorized());
        }
        assertThat(statusOf(order)).isEqualTo("PENDING_PAYMENT");

        webhook("order", "ORDDESCONOCIDA", "100").andExpect(status().isOk());
        MP.failures.put("GET order", 500);
        webhook("order", mpId, "100").andExpect(status().isBadGateway());
        MP.failures.clear();
        // Firmado con el id en minúsculas.
        mockMvc.perform(post("/api/public/mercado-pago/webhook").queryParam("data.id", mpId)
                        .header("x-request-id", "r")
                        .header("x-signature", "ts=1,v1=" + sign("id:" + mpId.toLowerCase() + ";request-id:r;ts:1;"))
                        .contentType("application/json").content("{\"type\":\"order\"}"))
                .andExpect(status().isOk());
        assertThat(statusOf(order)).isEqualTo("RECEIVED");
    }

    @Test
    void paymentThatDoesNotMatch_neverReachesTheBusiness() throws Exception {
        connect(owner, businessId);
        List<Map.Entry<String, String>> changes = List.of(
                Map.entry("total_amount", "1.00"), Map.entry("total_paid_amount", "1.00"),
                Map.entry("user_id", "999"), Map.entry("external_reference", "otra"), Map.entry("currency", "USD"));

        for (Map.Entry<String, String> change : changes) {
            String order = createOrder();
            String mpId = checkout(order).replace("https://mp.test/pagar/", "");
            MP.pay(MP.orders.get(mpId));
            MP.orders.get(mpId).put(change.getKey(), change.getValue());
            webhook("order", mpId, "100").andExpect(status().isOk());
            assertThat(statusOf(order)).as(change.getKey()).isEqualTo("PENDING_PAYMENT");
            checkoutRequest(order).andExpect(status().isConflict());
        }
        orders(owner).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void customerCheck_worksWithoutWebhooks_andRejectedPaymentsCanBeRetried() throws Exception {
        connect(owner, businessId);
        String order = createOrder();
        String firstUrl = checkout(order);
        MP.onlyOrder().put("status", "failed");
        olderCheck();

        check(order).andExpect(jsonPath("$.paymentStatus").value("FAILED"))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
        String secondUrl = checkout(order);
        assertThat(secondUrl).isNotEqualTo(firstUrl);

        ObjectNode second = MP.orders.get(secondUrl.replace("https://mp.test/pagar/", ""));
        second.put("status", "processing");
        olderCheck();
        check(order).andExpect(jsonPath("$.paymentStatus").value("PROCESSING"));
        checkoutRequest(order).andExpect(status().isConflict());

        MP.pay(second);
        olderCheck();
        check(order).andExpect(jsonPath("$.status").value("RECEIVED"));

        // Si el primero también se acredita, se devuelve sin tocar el pedido.
        ObjectNode first = MP.orders.get(firstUrl.replace("https://mp.test/pagar/", ""));
        MP.pay(first);
        webhook("order", id(first), "100").andExpect(status().isOk());
        jobs.updatePayments();
        assertThat(first.path("status").asString()).isEqualTo("refunded");
        assertThat(second.path("status").asString()).isEqualTo("processed");
        assertThat(statusOf(order)).isEqualTo("RECEIVED");
    }

    @Test
    void failedCreation_canBeRetried() throws Exception {
        connect(owner, businessId);
        String order = createOrder();
        MP.failures.put("POST orders", 500);
        checkoutRequest(order).andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value(containsString("Mercado Pago")));
        MP.failures.clear();
        checkout(order);
    }

    @Test
    void simultaneousRequests_createOnePayment_andReceiveItOnce() throws Exception {
        connect(owner, businessId);
        String order = createOrder();
        List<Integer> results = inParallel(8, () -> checkoutRequest(order).andReturn().getResponse().getStatus());
        assertThat(results).contains(200).allMatch(it -> it == 200 || it == 409);
        assertThat(MP.count("POST orders")).isEqualTo(1);

        MP.pay(MP.onlyOrder());
        String mpId = id(MP.onlyOrder());
        assertThat(inParallel(8, () -> webhook("order", mpId, "100").andReturn().getResponse().getStatus()))
                .containsOnly(200);
        assertThat(statusOf(order)).isEqualTo("RECEIVED");

        inParallel(8, () -> refundRequest(owner, order).andReturn().getResponse().getStatus());
        assertThat(statusOf(order)).isEqualTo("CANCELED");
        assertThat(count("refund")).isEqualTo(1);
        assertThat(MP.requests.stream().filter(it -> it.route().equals("POST refund"))
                .map(FakeMercadoPago.Request::idempotencyKey).distinct()).hasSize(1);
    }

    // --- Vencimiento ---

    @Test
    void unpaidOrder_expires_andItsPaymentIsCanceled() throws Exception {
        connect(owner, businessId);
        String order = createOrder();
        checkout(order);
        String neverStarted = createOrder();
        jobs.updatePayments();
        assertThat(statusOf(order)).isEqualTo("PENDING_PAYMENT");

        expireOrders();
        checkoutRequest(neverStarted).andExpect(status().isConflict());
        jobs.updatePayments();
        assertThat(statusOf(order)).isEqualTo("EXPIRED");
        assertThat(statusOf(neverStarted)).isEqualTo("EXPIRED");
        assertThat(MP.onlyOrder().path("status").asString()).isEqualTo("canceled");
        orders(owner).andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(as(owner, post("/api/businesses/{id}/orders/{code}/accept", businessId, order)))
                .andExpect(status().isConflict());
    }

    @Test
    void orderPaidJustInTime_isReceived_evenIfTheWebhookWasLost() throws Exception {
        connect(owner, businessId);
        String order = createOrder();
        checkout(order);
        MP.pay(MP.onlyOrder());
        expireOrders();

        MP.failures.put("GET order", 500);
        jobs.updatePayments();
        assertThat(statusOf(order)).isEqualTo("PENDING_PAYMENT");
        MP.failures.clear();
        jobs.updatePayments();
        assertThat(statusOf(order)).isEqualTo("RECEIVED");
    }

    @Test
    void latePayment_waitsForTheBusinessDecision() throws Exception {
        connect(owner, businessId);
        String accepted = latePayment();
        String refunded = latePayment();

        orders(employee).andExpect(jsonPath("$[0].needsDecision").value(true))
                .andExpect(jsonPath("$[1].needsDecision").value(true));
        mockMvc.perform(as(employee, post("/api/businesses/{id}/orders/{code}/accept", businessId, accepted)))
                .andExpect(status().isNoContent());
        assertThat(statusOf(accepted)).isEqualTo("RECEIVED");

        refundRequest(owner, refunded).andExpect(status().isNoContent());
        assertThat(statusOf(refunded)).isEqualTo("CANCELED");
    }

    // --- Reembolso ---

    @Test
    void refund_cancelsTheOrder_onlyWhenMercadoPagoConfirms() throws Exception {
        String order = paidOrder();
        refundRequest(employee, order).andExpect(status().isForbidden());
        refundRequest(createUser("stranger"), order).andExpect(status().isNotFound());
        assertThat(MP.count("POST refund")).isZero();

        MP.failures.put("POST refund", 400);
        refundRequest(owner, order).andExpect(status().isNoContent());
        assertThat(statusOf(order)).isEqualTo("REFUND_IN_PROGRESS");
        orders(owner).andExpect(jsonPath("$[0].refundProblem").value(containsString("saldo disponible")));

        MP.failures.clear();
        refundRequest(owner, order).andExpect(status().isNoContent());
        assertThat(statusOf(order)).isEqualTo("CANCELED");
        orders(owner).andExpect(jsonPath("$[0].refundProblem").value(nullValue()));
        refundRequest(owner, order).andExpect(status().isConflict());
        List<String> keys = MP.requests.stream().filter(it -> it.route().equals("POST refund"))
                .map(FakeMercadoPago.Request::idempotencyKey).toList();
        assertThat(keys).hasSize(2).doesNotHaveDuplicates();
    }

    @Test
    void refundWithoutAnswer_isRetriedWithTheSameKey() throws Exception {
        String order = paidOrder();
        MP.failures.put("POST refund", 503);
        refundRequest(owner, order).andExpect(status().isNoContent());
        assertThat(statusOf(order)).isEqualTo("REFUND_IN_PROGRESS");
        orders(owner).andExpect(jsonPath("$[0].refundProblem").value(nullValue()));

        MP.failures.clear();
        jobs.updatePayments();
        assertThat(statusOf(order)).isEqualTo("REFUND_IN_PROGRESS");
        jdbc.update("UPDATE refund SET attempted_at = ?", OffsetDateTime.now().minusMinutes(2));
        jobs.updatePayments();
        assertThat(statusOf(order)).isEqualTo("CANCELED");
        assertThat(MP.requests.stream().filter(it -> it.route().equals("POST refund"))
                .map(FakeMercadoPago.Request::idempotencyKey).distinct()).hasSize(1);
    }

    @Test
    void refundMadeInMercadoPago_cancelsTheOrder_andTheAccountCanBeDisconnected() throws Exception {
        String external = paidOrder();
        MP.onlyOrder().put("status", "refunded");
        webhook("order", id(MP.onlyOrder()), "100").andExpect(status().isOk());
        assertThat(statusOf(external)).isEqualTo("CANCELED");

        MP.orders.clear();
        jdbc.update("UPDATE payment SET mp_order_id = 'viejo'");
        String order = paidOrder();
        mockMvc.perform(as(owner, delete("/api/businesses/{id}/payment-settings/connection", businessId)));
        refundRequest(owner, order).andExpect(status().isNoContent());
        assertThat(statusOf(order)).isEqualTo("CANCELED");
    }

    // --- Pedidos en vivo ---

    @Test
    void order_advancesOneStepAtATime_andMistakesCanBeCorrected() throws Exception {
        String order = paidOrder();
        changeStatus(createUser("stranger"), order, "RECEIVED", "IN_PREPARATION").andExpect(status().isNotFound());
        changeStatus(owner, order, "RECEIVED", "READY").andExpect(status().isConflict());
        changeStatus(owner, order, "RECEIVED", "CANCELED").andExpect(status().isConflict());
        changeStatus(owner, order, "PENDING_PAYMENT", "RECEIVED").andExpect(status().isConflict());
        assertThat(statusOf(order)).isEqualTo("RECEIVED");

        changeStatus(employee, order, "RECEIVED", "IN_PREPARATION").andExpect(status().isNoContent());
        // Otra persona tocó el mismo botón: no avanza dos veces.
        changeStatus(owner, order, "RECEIVED", "IN_PREPARATION").andExpect(status().isNoContent());
        assertThat(statusOf(order)).isEqualTo("IN_PREPARATION");
        changeStatus(employee, order, "IN_PREPARATION", "READY").andExpect(status().isNoContent());
        changeStatus(owner, order, "RECEIVED", "IN_PREPARATION").andExpect(status().isConflict());
        assertThat(statusOf(order)).isEqualTo("READY");
        changeStatus(employee, order, "READY", "DELIVERED").andExpect(status().isNoContent());
        refundRequest(owner, order).andExpect(status().isConflict());
        orders(owner).andExpect(jsonPath("$[0].status").value("DELIVERED"));

        changeStatus(employee, order, "DELIVERED", "READY").andExpect(status().isNoContent());
        refundRequest(owner, order).andExpect(status().isNoContent());
        changeStatus(employee, order, "READY", "DELIVERED").andExpect(status().isConflict());
        assertThat(statusOf(order)).isEqualTo("CANCELED");
    }

    @Test
    void unpaidOrder_cannotAdvance() throws Exception {
        connect(owner, businessId);
        String order = createOrder();
        changeStatus(owner, order, "RECEIVED", "IN_PREPARATION").andExpect(status().isConflict());
        assertThat(statusOf(order)).isEqualTo("PENDING_PAYMENT");
    }

    @Test
    void screens_areToldAboutChanges_withoutHoldingDatabaseConnections() throws Exception {
        String url = "http://localhost:" + port + "/api/businesses/" + businessId + "/orders";
        HttpClient client = HttpClient.newHttpClient();
        try {
            assertThat(client.send(HttpRequest.newBuilder(URI.create(url + "/stream")).build(),
                    HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(401);
            assertThat(openStream(client, url, createUser("stranger")).statusCode()).isEqualTo(404);

            // Más pantallas que conexiones a la base (10).
            List<BufferedReader> screens = new ArrayList<>();
            for (int i = 0; i < 15; i++) {
                HttpResponse<InputStream> response = openStream(client, url, i % 2 == 0 ? owner : employee);
                assertThat(response.statusCode()).isEqualTo(200);
                screens.add(new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8)));
            }
            for (BufferedReader screen : screens) {
                waitFor(screen, "event:connected");
            }

            String order = paidOrder();
            for (BufferedReader screen : screens) {
                waitFor(screen, "event:changed");
            }
            changeStatus(owner, order, "RECEIVED", "IN_PREPARATION").andExpect(status().isNoContent());
            for (BufferedReader screen : screens) {
                waitFor(screen, "event:changed");
            }
        } finally {
            // close() esperaría a que terminen las conexiones en vivo.
            client.shutdownNow();
        }
    }

    @Test
    void session_canBeRenewed_onlyWhileItIsValid() throws Exception {
        String token = JsonPath.read(body(mockMvc.perform(as(owner, post("/api/session/renew")))
                .andExpect(status().isOk())), "$.token");
        mockMvc.perform(get("/api/businesses/{id}/orders", businessId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/session/renew")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/session/renew").header("Authorization", "Bearer x"))
                .andExpect(status().isUnauthorized());
    }

    // --- Ayudas ---

    private ResultActions changeStatus(User user, String order, String from, String to) throws Exception {
        return mockMvc.perform(as(user, post("/api/businesses/{id}/orders/{code}/status", businessId, order))
                .contentType("application/json").content("{\"from\":\"%s\",\"to\":\"%s\"}".formatted(from, to)));
    }

    private HttpResponse<InputStream> openStream(HttpClient client, String url, User user) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(url + "/stream"))
                .header("Authorization", "Bearer " + jwtService.generateToken(user)).build(),
                HttpResponse.BodyHandlers.ofInputStream());
    }

    private void waitFor(BufferedReader screen, String line) throws Exception {
        CompletableFuture<Boolean> found = CompletableFuture.supplyAsync(() ->
                screen.lines().anyMatch(line::equals));
        assertThat(found.get(5, TimeUnit.SECONDS)).isTrue();
    }

    private String paidOrder() throws Exception {
        connect(owner, businessId);
        String order = createOrder();
        String mpId = checkout(order).replace("https://mp.test/pagar/", "");
        MP.pay(MP.orders.get(mpId));
        webhook("order", mpId, "100").andExpect(status().isOk());
        assertThat(statusOf(order)).isEqualTo("RECEIVED");
        return order;
    }

    /** Mercado Pago lo estaba revisando cuando venció, y después lo acreditó. */
    private String latePayment() throws Exception {
        String order = createOrder();
        String mpId = checkout(order).replace("https://mp.test/pagar/", "");
        MP.orders.get(mpId).put("status", "processing");
        expireOrders();
        jobs.updatePayments();
        assertThat(statusOf(order)).isEqualTo("EXPIRED");
        MP.pay(MP.orders.get(mpId));
        webhook("order", mpId, "100").andExpect(status().isOk());
        assertThat(statusOf(order)).isEqualTo("EXPIRED");
        return order;
    }

    private void connect(User user, long business) throws Exception {
        finishConnection(user, stateOf(startConnection(user, business))).andExpect(status().isOk());
    }

    private String startConnection(User user, long business) throws Exception {
        return JsonPath.read(body(mockMvc.perform(as(user, post("/api/businesses/{id}/payment-settings/connection", business))
                .contentType("application/json").content("{\"acceptsCommission\":true}"))
                .andExpect(status().isOk())), "$.authorizationUrl");
    }

    private String stateOf(String url) {
        return UriComponentsBuilder.fromUriString(url).build().getQueryParams().getFirst("state");
    }

    private ResultActions finishConnection(User user, String state) throws Exception {
        return mockMvc.perform(as(user, post("/api/mercado-pago/connection")).contentType("application/json")
                .content("{\"code\":\"code\",\"state\":\"%s\"}".formatted(state)));
    }

    private ResultActions settings(User user) throws Exception {
        return mockMvc.perform(as(user, get("/api/businesses/{id}/payment-settings", businessId)));
    }

    private OffsetDateTime trialEnd() throws Exception {
        return OffsetDateTime.parse(JsonPath.read(body(settings(owner)), "$.trialEndsAt"));
    }

    private String createOrder() throws Exception {
        long itemId = jdbc.queryForObject("SELECT id FROM item WHERE name = 'Muzzarella' AND category_id IN "
                + "(SELECT id FROM category WHERE business_id = ?)", Long.class, businessId);
        return JsonPath.read(body(mockMvc.perform(post("/api/public/tables/{code}/orders", tableCode)
                .contentType("application/json")
                .content("{\"requestId\":\"%s\",\"expectedTotal\":16300.75,\"lines\":[{\"itemId\":%d,\"optionIds\":[],\"quantity\":1}]}"
                        .formatted(UUID.randomUUID(), itemId))).andExpect(status().isCreated())), "$.code");
    }

    private ResultActions checkoutRequest(String order) throws Exception {
        return mockMvc.perform(post("/api/public/orders/{code}/checkout", order));
    }

    private String checkout(String order) throws Exception {
        return JsonPath.read(body(checkoutRequest(order).andExpect(status().isOk())), "$.checkoutUrl");
    }

    private ResultActions check(String order) throws Exception {
        return mockMvc.perform(post("/api/public/orders/{code}/payment-check", order)).andExpect(status().isOk());
    }

    private String statusOf(String order) throws Exception {
        return JsonPath.read(body(mockMvc.perform(get("/api/public/orders/{code}", order))), "$.status");
    }

    private ResultActions orders(User user) throws Exception {
        return mockMvc.perform(as(user, get("/api/businesses/{id}/orders", businessId))).andExpect(status().isOk());
    }

    private ResultActions refundRequest(User user, String order) throws Exception {
        return mockMvc.perform(as(user, post("/api/businesses/{id}/orders/{code}/refund", businessId, order)));
    }

    private ResultActions webhook(String type, String dataId, String userId) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/public/mercado-pago/webhook")
                .header("x-request-id", "r")
                .header("x-signature", "ts=1,v1=" + sign((dataId == null ? "" : "id:" + dataId + ";") + "request-id:r;ts:1;"))
                .contentType("application/json")
                .content("{\"type\":\"%s\",\"user_id\":\"%s\"}".formatted(type, userId));
        return mockMvc.perform(dataId == null ? request : request.queryParam("data.id", dataId));
    }

    private String sign(String manifest) {
        return HexFormat.of().formatHex(Hmac.sha256(WEBHOOK_SECRET, manifest));
    }

    private String id(ObjectNode order) {
        return order.path("id").asString();
    }

    private void olderCheck() {
        jdbc.update("UPDATE payment SET checked_at = ?", OffsetDateTime.now().minusSeconds(10));
    }

    private void expireOrders() {
        jdbc.update("UPDATE customer_order SET expires_at = ? WHERE status = 'PENDING_PAYMENT'",
                OffsetDateTime.now().minusSeconds(1));
    }

    private long count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
    }

    private <T> List<T> inParallel(int times, Callable<T> task) throws Exception {
        try (var executor = Executors.newFixedThreadPool(times)) {
            List<T> results = new ArrayList<>();
            for (Future<T> future : executor.invokeAll(Collections.nCopies(times, task))) {
                results.add(future.get());
            }
            return results;
        }
    }

    private MockHttpServletRequestBuilder as(User user, MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + jwtService.generateToken(user));
    }

    private String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private User createUser(String name) {
        User user = new User();
        user.setGoogleSub("payment-" + name);
        user.setEmail(name + "@example.com");
        user.setName(name);
        user.setActive(true);
        return userRepository.save(user);
    }

    private long createBusiness(User businessOwner, String name) {
        OffsetDateTime now = OffsetDateTime.now();
        String slug = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO business (owner_id, name, slug, published, active, commission_percent, created_at, updated_at) "
                + "VALUES (?, ?, ?, TRUE, TRUE, 1, ?, ?)", businessOwner.getId(), name, slug, now, now);
        long id = jdbc.queryForObject("SELECT id FROM business WHERE slug = ?", Long.class, slug);
        jdbc.update("INSERT INTO business_member (business_id, user_id, role, created_at) VALUES (?, ?, 'OWNER', ?)",
                id, businessOwner.getId(), now);
        jdbc.update("INSERT INTO dining_table (business_id, name, code, active, created_at) VALUES (?, 'Mesa 4', ?, TRUE, ?)",
                id, "mesa-" + id, now);
        jdbc.update("INSERT INTO category (business_id, name, display_order, active, created_at) VALUES (?, 'Pizzas', 0, TRUE, ?)",
                id, now);
        jdbc.update("INSERT INTO item (category_id, name, price, available, featured, display_order, active, created_at, updated_at) "
                + "SELECT id, 'Muzzarella', 16300.75, TRUE, FALSE, 0, TRUE, ?, ? FROM category WHERE business_id = ?", now, now, id);
        return id;
    }
}
