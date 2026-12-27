package com.localia.api.order.dto;

import com.localia.api.order.entity.CustomerOrder;
import com.localia.api.order.entity.OrderItem;
import com.localia.api.order.entity.OrderItemOption;
import com.localia.api.order.entity.OrderStatus;
import com.localia.api.payment.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/** @param paymentStatus el del último intento de pago; null si todavía no empezó a pagar */
public record PublicOrderResponse(
        String code,
        String businessName,
        String tableName,
        OrderStatus status,
        BigDecimal total,
        OffsetDateTime createdAt,
        OffsetDateTime expiresAt,
        PaymentStatus paymentStatus,
        List<Line> lines
) {

    public record Line(
            String name,
            List<String> options,
            String note,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal total
    ) {

        static Line from(OrderItem item) {
            return new Line(
                    item.getName(),
                    item.getOptions().stream().map(OrderItemOption::getName).toList(),
                    item.getNote(),
                    item.getQuantity(),
                    item.getUnitPrice(),
                    item.getTotal()
            );
        }
    }

    public static PublicOrderResponse from(CustomerOrder order, PaymentStatus paymentStatus) {
        return new PublicOrderResponse(
                order.getCode(),
                order.getBusiness().getName(),
                order.getTableName(),
                order.getStatus(),
                order.getTotal(),
                order.getCreatedAt(),
                order.getExpiresAt(),
                paymentStatus,
                order.getItems().stream().map(Line::from).toList()
        );
    }
}
