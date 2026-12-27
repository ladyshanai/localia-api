package com.localia.api.order.dto;

import java.math.BigDecimal;
import java.util.List;

/** Una línea por cada una recibida, en el mismo orden. El total suma solo las que se pueden pedir. */
public record QuoteResponse(List<Line> lines, BigDecimal total) {

    /**
     * @param problem por qué no se puede pedir; si no es null, los precios son null
     */
    public record Line(BigDecimal unitPrice, BigDecimal total, String problem) {
    }
}
