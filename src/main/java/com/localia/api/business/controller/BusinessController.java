package com.localia.api.business.controller;

import com.localia.api.business.dto.BusinessResponse;
import com.localia.api.business.dto.CreateBusinessRequest;
import com.localia.api.business.dto.UpdateBusinessRequest;
import com.localia.api.business.service.BusinessService;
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
@RequestMapping("/api/businesses")
public class BusinessController {

    private final BusinessService businessService;

    public BusinessController(BusinessService businessService) {
        this.businessService = businessService;
    }

    @PostMapping
    public ResponseEntity<BusinessResponse> createBusiness(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody CreateBusinessRequest request
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(businessService.createBusiness(user, request));
    }

    @GetMapping
    public ResponseEntity<List<BusinessResponse>> getBusinesses(
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(
                businessService.getBusinessesForOwner(user)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<BusinessResponse> getBusinessById(
            @AuthenticationPrincipal User user,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                businessService.getBusinessForOwner(user, id)
        );
    }

    @PutMapping("/{id}")
    public ResponseEntity<BusinessResponse> updateBusiness(
            @AuthenticationPrincipal User user,
            @PathVariable Long id,
            @Valid @RequestBody UpdateBusinessRequest request
    ) {
        return ResponseEntity.ok(
                businessService.updateBusiness(user, id, request)
        );
    }
}
