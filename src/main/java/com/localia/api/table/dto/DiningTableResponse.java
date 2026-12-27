package com.localia.api.table.dto;

import com.localia.api.table.entity.DiningTable;

public record DiningTableResponse(Long id, String name, String code) {

    public static DiningTableResponse from(DiningTable table) {
        return new DiningTableResponse(table.getId(), table.getName(), table.getCode());
    }
}
