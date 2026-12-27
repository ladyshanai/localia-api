package com.localia.api.order.controller;

import com.localia.api.order.dto.BusinessOrderResponse;
import com.localia.api.order.dto.ChangeOrderStatusRequest;
import com.localia.api.order.service.BusinessOrderService;
import com.localia.api.order.service.OrderStreamService;
import com.localia.api.payment.service.RefundService;
import com.localia.api.user.entity.User;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/** Ver, aceptar y avanzar pedidos: dueños y empleados. Cancelar y devolver el dinero: solo dueños. */
@RestController
@RequestMapping("/api/businesses/{businessId}/orders")
public class BusinessOrderController {

    private final BusinessOrderService orderService;
    private final RefundService refundService;
    private final OrderStreamService streamService;

    public BusinessOrderController(
            BusinessOrderService orderService,
            RefundService refundService,
            OrderStreamService streamService
    ) {
        this.orderService = orderService;
        this.refundService = refundService;
        this.streamService = streamService;
    }

    @GetMapping
    public ResponseEntity<List<BusinessOrderResponse>> getOrders(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId
    ) {
        return ResponseEntity.ok(orderService.getOrders(user, businessId));
    }

    /** Avisa cada vez que hay que volver a pedir la lista. */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(@AuthenticationPrincipal User user, @PathVariable Long businessId) {
        return ResponseEntity.ok()
                // Para que un servidor intermedio no junte los avisos antes de entregarlos.
                .header("X-Accel-Buffering", "no")
                .body(streamService.open(user, businessId));
    }

    @PostMapping("/{code}/status")
    public ResponseEntity<Void> changeStatus(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable String code,
            @Valid @RequestBody ChangeOrderStatusRequest request
    ) {
        orderService.changeStatus(user, businessId, code, request.from(), request.to());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{code}/accept")
    public ResponseEntity<Void> accept(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable String code
    ) {
        orderService.accept(user, businessId, code);
        return ResponseEntity.noContent().build();
    }

    /** Responde aunque la devolución quede en curso: el resultado se ve en la lista. */
    @PostMapping("/{code}/refund")
    public ResponseEntity<Void> refund(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable String code
    ) {
        refundService.refund(user, businessId, code);
        return ResponseEntity.noContent().build();
    }
}
