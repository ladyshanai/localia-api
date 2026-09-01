package com.localia.api.catalog.controller;

import com.localia.api.catalog.dto.CatalogResponse;
import com.localia.api.catalog.dto.CreateCatalogRequest;
import com.localia.api.catalog.dto.UpdateCatalogRequest;
import com.localia.api.catalog.service.CatalogService;
import com.localia.api.user.entity.User;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/businesses/{businessId}/catalogs")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @PostMapping
    public ResponseEntity<CatalogResponse> createCatalog(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @Valid @RequestBody CreateCatalogRequest request
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(catalogService.createCatalog(user, businessId, request));
    }

    @GetMapping
    public ResponseEntity<List<CatalogResponse>> getCatalogs(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId
    ) {
        return ResponseEntity.ok(catalogService.getCatalogs(user, businessId));
    }

    @GetMapping("/{catalogId}")
    public ResponseEntity<CatalogResponse> getCatalog(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long catalogId
    ) {
        return ResponseEntity.ok(catalogService.getCatalog(user, businessId, catalogId));
    }

    @PutMapping("/{catalogId}")
    public ResponseEntity<CatalogResponse> updateCatalog(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long catalogId,
            @Valid @RequestBody UpdateCatalogRequest request
    ) {
        return ResponseEntity.ok(catalogService.updateCatalog(user, businessId, catalogId, request));
    }
}
