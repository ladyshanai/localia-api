package com.localia.api.payment.controller;

import com.localia.api.order.dto.PublicOrderResponse;
import com.localia.api.order.service.OrderService;
import com.localia.api.payment.dto.CheckoutResponse;
import com.localia.api.payment.service.PaymentService;
import com.localia.api.payment.service.WebhookService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/public")
public class PublicPaymentController {

    private final PaymentService paymentService;
    private final OrderService orderService;
    private final WebhookService webhookService;

    public PublicPaymentController(
            PaymentService paymentService,
            OrderService orderService,
            WebhookService webhookService
    ) {
        this.paymentService = paymentService;
        this.orderService = orderService;
        this.webhookService = webhookService;
    }

    @PostMapping("/orders/{orderCode}/checkout")
    public ResponseEntity<CheckoutResponse> startCheckout(@PathVariable String orderCode) {
        return ResponseEntity.ok(new CheckoutResponse(paymentService.startCheckout(orderCode)));
    }

    /** Devuelve el pedido después de consultar su pago en Mercado Pago. */
    @PostMapping("/orders/{orderCode}/payment-check")
    public ResponseEntity<PublicOrderResponse> checkPayment(@PathVariable String orderCode) {
        paymentService.checkForCustomer(orderCode);
        return ResponseEntity.ok(orderService.getOrder(orderCode));
    }

    /** Si algo falla responde con error, y Mercado Pago vuelve a avisar más tarde. */
    @PostMapping("/mercado-pago/webhook")
    public ResponseEntity<Void> receiveWebhook(
            @RequestHeader(name = "x-signature", required = false) String signature,
            @RequestHeader(name = "x-request-id", required = false) String requestId,
            @RequestParam(name = "data.id", required = false) String dataId,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        if (!webhookService.isAuthentic(signature, requestId, dataId)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (body != null) {
            Object userId = body.get("user_id");
            webhookService.process(
                    String.valueOf(body.get("type")), dataId, userId == null ? null : userId.toString());
        }
        return ResponseEntity.ok().build();
    }
}
