package com.localia.api.item.controller;

import com.localia.api.item.dto.CreateItemRequest;
import com.localia.api.item.dto.ItemResponse;
import com.localia.api.item.dto.UpdateItemAvailabilityRequest;
import com.localia.api.item.dto.UpdateItemFeaturedRequest;
import com.localia.api.item.dto.UpdateItemRequest;
import com.localia.api.item.service.ItemService;
import com.localia.api.user.entity.User;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/businesses/{businessId}/catalogs/{catalogId}/categories/{categoryId}/items")
public class ItemController {

    private final ItemService itemService;

    public ItemController(ItemService itemService) {
        this.itemService = itemService;
    }

    @PostMapping
    public ResponseEntity<ItemResponse> createItem(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long catalogId,
            @PathVariable Long categoryId,
            @Valid @RequestBody CreateItemRequest request
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(itemService.createItem(user, businessId, catalogId, categoryId, request));
    }

    @GetMapping
    public ResponseEntity<List<ItemResponse>> getItems(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long catalogId,
            @PathVariable Long categoryId
    ) {
        return ResponseEntity.ok(itemService.getItems(user, businessId, catalogId, categoryId));
    }

    @GetMapping("/{itemId}")
    public ResponseEntity<ItemResponse> getItem(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long catalogId,
            @PathVariable Long categoryId,
            @PathVariable Long itemId
    ) {
        return ResponseEntity.ok(itemService.getItem(user, businessId, catalogId, categoryId, itemId));
    }

    @PutMapping("/{itemId}")
    public ResponseEntity<ItemResponse> updateItem(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long catalogId,
            @PathVariable Long categoryId,
            @PathVariable Long itemId,
            @Valid @RequestBody UpdateItemRequest request
    ) {
        return ResponseEntity.ok(
                itemService.updateItem(user, businessId, catalogId, categoryId, itemId, request)
        );
    }

    @PatchMapping("/{itemId}/availability")
    public ResponseEntity<ItemResponse> updateAvailability(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long catalogId,
            @PathVariable Long categoryId,
            @PathVariable Long itemId,
            @Valid @RequestBody UpdateItemAvailabilityRequest request
    ) {
        return ResponseEntity.ok(
                itemService.updateAvailability(
                        user,
                        businessId,
                        catalogId,
                        categoryId,
                        itemId,
                        request.available()
                )
        );
    }

    @PatchMapping("/{itemId}/featured")
    public ResponseEntity<ItemResponse> updateFeatured(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long catalogId,
            @PathVariable Long categoryId,
            @PathVariable Long itemId,
            @Valid @RequestBody UpdateItemFeaturedRequest request
    ) {
        return ResponseEntity.ok(
                itemService.updateFeatured(
                        user,
                        businessId,
                        catalogId,
                        categoryId,
                        itemId,
                        request.featured()
                )
        );
    }

    @DeleteMapping("/{itemId}")
    public ResponseEntity<Void> deleteItem(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long catalogId,
            @PathVariable Long categoryId,
            @PathVariable Long itemId
    ) {
        itemService.deleteItem(user, businessId, catalogId, categoryId, itemId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(
            value = "/{itemId}/image",
            consumes = "multipart/form-data"
    )
    public ResponseEntity<ItemResponse> uploadImage(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long catalogId,
            @PathVariable Long categoryId,
            @PathVariable Long itemId,
            @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.ok(
                itemService.updateImage(user, businessId, catalogId, categoryId, itemId, file)
        );
    }
}
