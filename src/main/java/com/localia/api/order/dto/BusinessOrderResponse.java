package com.localia.api.order.dto;

import com.localia.api.order.entity.CustomerOrder;
import com.localia.api.order.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Pedido tal como lo ve el local.
 *
 * @param needsDecision el pago se acreditó después de vencer el pedido: hay que aceptarlo o devolverlo
 * @param refundProblem por qué falló la devolución; null si no falló
 * @param chargedBack   el cliente desconoció el pago ante su banco
 */
public record BusinessOrderResponse(
        String code,
        String tableName,
        OrderStatus status,
        BigDecimal total,
        OffsetDateTime paidAt,
        boolean needsDecision,
        String refundProblem,
        boolean chargedBack,
        List<PublicOrderResponse.Line> lines
) {

    public static BusinessOrderResponse from(
            CustomerOrder order,
            OffsetDateTime paidAt,
            boolean needsDecision,
            String refundProblem,
            boolean chargedBack
    ) {
        return new BusinessOrderResponse(
                order.getCode(),
                order.getTableName(),
                order.getStatus(),
                order.getTotal(),
                paidAt,
                needsDecision,
                refundProblem,
                chargedBack,
                order.getItems().stream().map(PublicOrderResponse.Line::from).toList()
        );
    }
}
