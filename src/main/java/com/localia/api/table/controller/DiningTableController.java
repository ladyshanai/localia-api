package com.localia.api.table.controller;

import com.localia.api.table.dto.CreateTablesRequest;
import com.localia.api.table.dto.DiningTableResponse;
import com.localia.api.table.dto.RenameTableRequest;
import com.localia.api.table.service.DiningTableService;
import com.localia.api.user.entity.User;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/businesses/{businessId}/tables")
public class DiningTableController {

    private final DiningTableService tableService;

    public DiningTableController(DiningTableService tableService) {
        this.tableService = tableService;
    }

    @GetMapping
    public ResponseEntity<List<DiningTableResponse>> getTables(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId
    ) {
        return ResponseEntity.ok(tableService.getTables(user, businessId));
    }

    @PostMapping
    public ResponseEntity<List<DiningTableResponse>> createTables(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @Valid @RequestBody CreateTablesRequest request
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(tableService.createTables(user, businessId, request));
    }

    @PutMapping("/{tableId}")
    public ResponseEntity<DiningTableResponse> renameTable(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long tableId,
            @Valid @RequestBody RenameTableRequest request
    ) {
        return ResponseEntity.ok(tableService.renameTable(user, businessId, tableId, request));
    }

    @PostMapping("/{tableId}/code")
    public ResponseEntity<DiningTableResponse> renewCode(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long tableId
    ) {
        return ResponseEntity.ok(tableService.renewCode(user, businessId, tableId));
    }

    @DeleteMapping("/{tableId}")
    public ResponseEntity<Void> deleteTable(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long tableId
    ) {
        tableService.deleteTable(user, businessId, tableId);
        return ResponseEntity.noContent().build();
    }
}
