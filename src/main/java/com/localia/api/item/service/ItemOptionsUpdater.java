package com.localia.api.item.service;

import com.localia.api.item.dto.OptionGroupRequest;
import com.localia.api.item.entity.Item;
import com.localia.api.item.entity.ItemOption;
import com.localia.api.item.entity.ItemOptionGroup;
import com.localia.api.item.exception.InvalidItemException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Deja las opciones del producto exactamente como las pide el dueño: conserva las que
 * traen id, crea las nuevas y borra las que ya no están.
 */
@Component
class ItemOptionsUpdater {

    void update(Item item, List<OptionGroupRequest> requests) {
        Map<Long, ItemOptionGroup> existing = new HashMap<>();
        item.getOptionGroups().forEach(group -> existing.put(group.getId(), group));

        List<ItemOptionGroup> groups = new ArrayList<>();

        for (OptionGroupRequest request : requests) {
            validateRange(request);

            ItemOptionGroup group = request.id() == null
                    ? new ItemOptionGroup(item)
                    : takeOrThrow(existing, request.id());

            group.setName(request.name().trim());
            group.setMinSelections(request.minSelections());
            group.setMaxSelections(request.maxSelections());
            group.setDisplayOrder(groups.size());
            updateOptions(group, request.options());
            groups.add(group);
        }

        item.getOptionGroups().clear();
        item.getOptionGroups().addAll(groups);
    }

    private void updateOptions(ItemOptionGroup group, List<OptionGroupRequest.Option> requests) {
        Map<Long, ItemOption> existing = new HashMap<>();
        group.getOptions().forEach(option -> existing.put(option.getId(), option));

        List<ItemOption> options = new ArrayList<>();

        for (OptionGroupRequest.Option request : requests) {
            ItemOption option = request.id() == null
                    ? new ItemOption(group)
                    : takeOrThrow(existing, request.id());

            option.setName(request.name().trim());
            option.setAdditionalPrice(request.additionalPrice());
            option.setAvailable(request.available());
            option.setDisplayOrder(options.size());
            options.add(option);
        }

        group.getOptions().clear();
        group.getOptions().addAll(options);
    }

    private void validateRange(OptionGroupRequest request) {
        if (request.minSelections() > request.maxSelections()) {
            throw new InvalidItemException(
                    "En \"" + request.name().trim() + "\", el mínimo no puede superar al máximo."
            );
        }

        if (request.maxSelections() > request.options().size()) {
            throw new InvalidItemException(
                    "En \"" + request.name().trim() + "\", el máximo no puede superar la cantidad de opciones."
            );
        }
    }

    /** Al retirarla del mapa, un id repetido o de otro producto se rechaza. */
    private <T> T takeOrThrow(Map<Long, T> existing, Long id) {
        T found = existing.remove(id);

        if (found == null) {
            throw new InvalidItemException("Las opciones cambiaron. Recargá la página e intentá de nuevo.");
        }

        return found;
    }
}
