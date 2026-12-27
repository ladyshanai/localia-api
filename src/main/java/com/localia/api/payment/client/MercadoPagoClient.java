package com.localia.api.payment.client;

import com.localia.api.payment.config.MercadoPagoProperties;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.InputStream;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/** Llamados a Mercado Pago. No guarda nada: los tokens llegan en cada llamado. */
@Component
public class MercadoPagoClient {

    private final MercadoPagoProperties properties;
    private final JsonMapper jsonMapper;
    private final RestClient restClient;

    public MercadoPagoClient(MercadoPagoProperties properties, JsonMapper jsonMapper) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        requestFactory.setReadTimeout(Duration.ofSeconds(15));
        this.restClient = RestClient.builder()
                .baseUrl(properties.apiUrl())
                .requestFactory(requestFactory)
                .build();
    }

    public MercadoPagoToken exchangeCode(String code, String codeVerifier) {
        Map<String, Object> body = oauthRequest("authorization_code");
        body.put("code", code);
        body.put("redirect_uri", properties.redirectUri());
        body.put("code_verifier", codeVerifier);
        return toToken(send(HttpMethod.POST, "/oauth/token", null, null, body));
    }

    public MercadoPagoToken refresh(String refreshToken) {
        Map<String, Object> body = oauthRequest("refresh_token");
        body.put("refresh_token", refreshToken);
        return toToken(send(HttpMethod.POST, "/oauth/token", null, null, body));
    }

    /** Identificador de la cuenta dueña del token. */
    public String getUserId(String accessToken) {
        return required(send(HttpMethod.GET, "/users/me", accessToken, null, null), "id");
    }

    public MercadoPagoOrder createOrder(String accessToken, String idempotencyKey, Map<String, Object> order) {
        return toOrder(send(HttpMethod.POST, "/v1/orders", accessToken, idempotencyKey, order));
    }

    public MercadoPagoOrder getOrder(String accessToken, String id) {
        return toOrder(send(HttpMethod.GET, "/v1/orders/" + id, accessToken, null, null));
    }

    public void cancelOrder(String accessToken, String idempotencyKey, String id) {
        send(HttpMethod.POST, "/v1/orders/" + id + "/cancel", accessToken, idempotencyKey, null);
    }

    /** Sin cuerpo: devuelve el total. */
    public void refundOrder(String accessToken, String idempotencyKey, String id) {
        send(HttpMethod.POST, "/v1/orders/" + id + "/refund", accessToken, idempotencyKey, null);
    }

    private Map<String, Object> oauthRequest(String grantType) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("client_id", properties.clientId());
        body.put("client_secret", properties.clientSecret());
        body.put("grant_type", grantType);
        return body;
    }

    private JsonNode send(HttpMethod method, String path, String accessToken, String idempotencyKey, Object body) {
        try {
            RestClient.RequestBodySpec request = restClient.method(method)
                    .uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON);
            if (accessToken != null) {
                request.header("Authorization", "Bearer " + accessToken);
            }
            if (idempotencyKey != null) {
                request.header("X-Idempotency-Key", idempotencyKey);
            }
            if (body != null) {
                // Como bytes, para que viaje con su tamaño y no en fragmentos.
                request.body(jsonMapper.writeValueAsBytes(body));
            }
            return request.exchange((sent, response) -> {
                JsonNode json = parse(response.getBody());
                if (!response.getStatusCode().is2xxSuccessful()) {
                    throw new MercadoPagoException(response.getStatusCode().value(), errorCode(json));
                }
                return json;
            });
        } catch (ResourceAccessException e) {
            throw new MercadoPagoException(0, "sin conexión");
        }
    }

    private JsonNode parse(InputStream body) {
        try {
            return jsonMapper.readTree(body);
        } catch (JacksonException e) {
            return jsonMapper.createObjectNode();
        }
    }

    private String errorCode(JsonNode json) {
        String code = text(json.path("errors").path(0), "code");
        return code != null ? code : text(json, "error");
    }

    private MercadoPagoToken toToken(JsonNode json) {
        return new MercadoPagoToken(
                required(json, "access_token"),
                text(json, "refresh_token"),
                Long.parseLong(required(json, "expires_in")),
                required(json, "user_id")
        );
    }

    private MercadoPagoOrder toOrder(JsonNode json) {
        return new MercadoPagoOrder(
                required(json, "id"),
                required(json, "status"),
                text(json, "user_id"),
                text(json, "external_reference"),
                text(json, "currency"),
                decimal(json, "total_amount"),
                decimal(json, "total_paid_amount"),
                text(json, "checkout_url")
        );
    }

    private String required(JsonNode json, String field) {
        String value = text(json, field);
        if (value == null) {
            throw new MercadoPagoException(0, "falta " + field + " en la respuesta");
        }
        return value;
    }

    private String text(JsonNode json, String field) {
        JsonNode value = json.path(field);
        return value.isValueNode() && !value.isNull() ? value.asString() : null;
    }

    private BigDecimal decimal(JsonNode json, String field) {
        String value = text(json, field);
        return value == null ? null : new BigDecimal(value);
    }
}
