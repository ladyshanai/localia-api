package com.localia.api.order.controller;

import com.localia.api.order.dto.CreateOrderRequest;
import com.localia.api.order.dto.PublicOrderResponse;
import com.localia.api.order.dto.QuoteRequest;
import com.localia.api.order.dto.QuoteResponse;
import com.localia.api.order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public")
public class PublicOrderController {

    private final OrderService orderService;

    public PublicOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/tables/{tableCode}/quote")
    public ResponseEntity<QuoteResponse> quote(
            @PathVariable String tableCode,
            @Valid @RequestBody QuoteRequest request
    ) {
        return ResponseEntity.ok(orderService.quote(tableCode, request));
    }

    @PostMapping("/tables/{tableCode}/orders")
    public ResponseEntity<PublicOrderResponse> createOrder(
            @PathVariable String tableCode,
            @Valid @RequestBody CreateOrderRequest request
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(orderService.createOrder(tableCode, request));
    }

    @GetMapping("/orders/{orderCode}")
    public ResponseEntity<PublicOrderResponse> getOrder(@PathVariable String orderCode) {
        return ResponseEntity.ok(orderService.getOrder(orderCode));
    }
}
