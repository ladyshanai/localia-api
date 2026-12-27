package com.localia.api.publicmenu.controller;

import com.localia.api.publicmenu.dto.PublicItemDetailResponse;
import com.localia.api.publicmenu.dto.PublicMenuResponse;
import com.localia.api.publicmenu.service.PublicMenuService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/businesses/{businessSlug}")
public class PublicMenuController {

    private final PublicMenuService publicMenuService;

    public PublicMenuController(PublicMenuService publicMenuService) {
        this.publicMenuService = publicMenuService;
    }

    @GetMapping
    public ResponseEntity<PublicMenuResponse> getMenu(@PathVariable String businessSlug) {
        return ResponseEntity.ok(publicMenuService.getMenu(businessSlug));
    }

    @GetMapping("/items/{itemId}")
    public ResponseEntity<PublicItemDetailResponse> getItem(
            @PathVariable String businessSlug,
            @PathVariable Long itemId
    ) {
        return ResponseEntity.ok(publicMenuService.getItem(businessSlug, itemId));
    }
}
