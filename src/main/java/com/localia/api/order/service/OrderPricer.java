package com.localia.api.order.service;

import com.localia.api.item.entity.Item;
import com.localia.api.item.entity.ItemOption;
import com.localia.api.item.entity.ItemOptionGroup;
import com.localia.api.item.repository.ItemRepository;
import com.localia.api.order.dto.OrderLineRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Único lugar donde se calcula lo que paga el cliente, siempre con los datos guardados del menú. */
@Component
class OrderPricer {

    private final ItemRepository itemRepository;

    OrderPricer(ItemRepository itemRepository) {
        this.itemRepository = itemRepository;
    }

    PricedLine price(Long businessId, OrderLineRequest request) {
        Item item = itemRepository
                .findByIdAndCategoryBusinessIdAndActiveTrueAndCategoryActiveTrue(request.itemId(), businessId)
                .orElse(null);

        if (item == null || !item.isAvailable()) {
            return PricedLine.rejected(item, "Ya no está disponible.");
        }

        Set<Long> pending = new HashSet<>(request.optionIds());
        List<PricedLine.Choice> choices = new ArrayList<>();
        BigDecimal unitPrice = item.getPromotionalPrice() != null ? item.getPromotionalPrice() : item.getPrice();

        for (ItemOptionGroup group : item.getOptionGroups()) {
            int selected = 0;

            for (ItemOption option : group.getOptions()) {
                if (!pending.remove(option.getId())) {
                    continue;
                }
                if (!option.isAvailable()) {
                    return PricedLine.rejected(item, "\"" + option.getName() + "\" ya no está disponible.");
                }
                selected++;
                choices.add(new PricedLine.Choice(group, option));
                unitPrice = unitPrice.add(option.getAdditionalPrice());
            }

            if (selected < group.getMinSelections() || selected > group.getMaxSelections()) {
                return PricedLine.rejected(item, "Revisá lo que elegiste en \"" + group.getName() + "\".");
            }
        }

        // Quedaron opciones que no son de este producto, o que el dueño borró.
        if (!pending.isEmpty()) {
            return PricedLine.rejected(item, "Sus opciones cambiaron.");
        }

        return new PricedLine(item, choices, unitPrice, request.quantity(), clean(request.note()), null);
    }

    private String clean(String note) {
        return note == null || note.isBlank() ? null : note.strip();
    }
}
