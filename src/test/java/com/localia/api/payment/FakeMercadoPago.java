package com.localia.api.payment;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/** Mercado Pago de mentira, con las mismas rutas y formatos que el real. */
class FakeMercadoPago {

    record Request(String route, String authorization, String idempotencyKey, JsonNode body) {
    }

    private final JsonMapper json = JsonMapper.shared();
    private final HttpServer server;
    final Map<String, ObjectNode> orders = new ConcurrentHashMap<>();
    final List<Request> requests = new CopyOnWriteArrayList<>();
    /** Ruta y código HTTP con que falla. */
    final Map<String, Integer> failures = new ConcurrentHashMap<>();
    /** Cuenta que autoriza en la próxima conexión. */
    volatile String accountId = "100";
    volatile String refreshToken = "refresh-1";

    FakeMercadoPago() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.setExecutor(Executors.newCachedThreadPool(task -> {
            Thread thread = new Thread(task);
            thread.setDaemon(true);
            return thread;
        }));
        server.createContext("/", this::handle);
        server.start();
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    void reset() {
        orders.clear();
        requests.clear();
        failures.clear();
        accountId = "100";
        refreshToken = "refresh-1";
    }

    ObjectNode onlyOrder() {
        return orders.values().iterator().next();
    }

    void pay(ObjectNode order) {
        order.put("status", "processed").put("status_detail", "accredited")
                .put("total_paid_amount", order.path("total_amount").asString());
    }

    long count(String route) {
        return requests.stream().filter(request -> request.route().equals(route)).count();
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            byte[] sent = exchange.getRequestBody().readAllBytes();
            JsonNode body = sent.length == 0 ? json.createObjectNode() : json.readTree(sent);
            String[] path = exchange.getRequestURI().getPath().split("/");
            String id = path.length > 3 ? path[3] : null;
            String route = exchange.getRequestMethod() + " "
                    + (path.length > 4 ? path[4] : id != null ? "order" : path[path.length - 1]);
            String authorization = exchange.getRequestHeaders().getFirst("Authorization");
            requests.add(new Request(
                    route, authorization, exchange.getRequestHeaders().getFirst("X-Idempotency-Key"), body));

            if (exchange.getRequestHeaders().containsKey("Transfer-Encoding")) {
                respond(exchange, 411, json.createObjectNode());
                return;
            }
            Integer failure = failures.get(route);
            if (failure != null) {
                respond(exchange, failure, json.createObjectNode().put("error", "simulated"));
                return;
            }
            switch (route) {
                case "POST token" -> {
                    ObjectNode token = json.createObjectNode()
                            .put("access_token", "access-" + accountId + "-" + requests.size())
                            .put("expires_in", 15552000).put("user_id", Long.parseLong(accountId));
                    if (refreshToken != null) {
                        token.put("refresh_token", refreshToken);
                    }
                    respond(exchange, 200, token);
                }
                case "GET me" -> respond(exchange, 200, json.createObjectNode().put("id", Long.parseLong(accountId)));
                case "POST orders" -> {
                    String orderId = "ORD" + (orders.size() + 1) + "ABC";
                    ObjectNode order = (ObjectNode) body.deepCopy();
                    order.put("id", orderId).put("status", "created").put("currency", "ARS")
                            .put("user_id", authorization.split("-")[1])
                            .put("checkout_url", "https://mp.test/pagar/" + orderId);
                    orders.put(orderId, order);
                    respond(exchange, 201, order);
                }
                case "GET order" -> respond(exchange, 200, orders.get(id));
                case "POST cancel" -> {
                    orders.get(id).put("status", "canceled");
                    respond(exchange, 200, orders.get(id));
                }
                case "POST refund" -> {
                    orders.get(id).put("status", "refunded");
                    respond(exchange, 201, orders.get(id));
                }
                default -> respond(exchange, 404, json.createObjectNode());
            }
        }
    }

    private void respond(HttpExchange exchange, int status, JsonNode body) throws IOException {
        byte[] bytes = json.writeValueAsString(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
