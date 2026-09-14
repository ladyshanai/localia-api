package com.localia.api.publiccatalog.controller;

import com.localia.api.publiccatalog.dto.PublicBusinessPageResponse;
import com.localia.api.publiccatalog.dto.PublicCatalogResponse;
import com.localia.api.publiccatalog.dto.PublicItemDetailResponse;
import com.localia.api.publiccatalog.service.PublicCatalogService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/businesses")
public class PublicCatalogController {

    private final PublicCatalogService publicCatalogService;

    public PublicCatalogController(PublicCatalogService publicCatalogService) {
        this.publicCatalogService = publicCatalogService;
    }

    @GetMapping("/{businessSlug}")
    public ResponseEntity<PublicBusinessPageResponse> getPublicBusiness(
            @PathVariable String businessSlug
    ) {
        return ResponseEntity.ok(
                publicCatalogService.getPublicBusiness(businessSlug)
        );
    }

    @GetMapping("/{businessSlug}/catalogs/{catalogId}")
    public ResponseEntity<PublicCatalogResponse> getPublicCatalog(
            @PathVariable String businessSlug,
            @PathVariable Long catalogId
    ) {
        return ResponseEntity.ok(
                publicCatalogService.getPublicCatalog(businessSlug, catalogId)
        );
    }

    @GetMapping("/{businessSlug}/catalogs/{catalogId}/items/{itemId}")
    public ResponseEntity<PublicItemDetailResponse> getPublicItem(
            @PathVariable String businessSlug,
            @PathVariable Long catalogId,
            @PathVariable Long itemId
    ) {
        return ResponseEntity.ok(
                publicCatalogService.getPublicItem(businessSlug, catalogId, itemId)
        );
    }
}
