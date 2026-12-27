package com.localia.api.order.service;

import com.localia.api.item.entity.Item;
import com.localia.api.item.entity.ItemOption;
import com.localia.api.item.entity.ItemOptionGroup;

import java.math.BigDecimal;
import java.util.List;

/** Producto elegido, con su precio actual. Si tiene un problema, no se puede pedir. */
record PricedLine(
        Item item,
        List<Choice> choices,
        BigDecimal unitPrice,
        int quantity,
        String note,
        String problem
) {

    record Choice(ItemOptionGroup group, ItemOption option) {
    }

    static PricedLine rejected(Item item, String problem) {
        return new PricedLine(item, List.of(), null, 0, null, problem);
    }

    BigDecimal total() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
