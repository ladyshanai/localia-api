package com.localia.api.order.controller;

import com.localia.api.order.dto.BusinessOrderResponse;
import com.localia.api.order.service.BusinessOrderService;
import com.localia.api.payment.service.RefundService;
import com.localia.api.user.entity.User;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Ver y aceptar pedidos: dueños y empleados. Cancelar y devolver el dinero: solo dueños. */
@RestController
@RequestMapping("/api/businesses/{businessId}/orders")
public class BusinessOrderController {

    private final BusinessOrderService orderService;
    private final RefundService refundService;

    public BusinessOrderController(BusinessOrderService orderService, RefundService refundService) {
        this.orderService = orderService;
        this.refundService = refundService;
    }

    @GetMapping
    public ResponseEntity<List<BusinessOrderResponse>> getOrders(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId
    ) {
        return ResponseEntity.ok(orderService.getOrders(user, businessId));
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
