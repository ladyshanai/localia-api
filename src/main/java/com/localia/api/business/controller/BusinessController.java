package com.localia.api.business.controller;

import com.localia.api.business.dto.BusinessResponse;
import com.localia.api.business.dto.CreateBusinessRequest;
import com.localia.api.business.dto.UpdateBusinessPublicationRequest;
import com.localia.api.business.dto.UpdateBusinessRequest;
import com.localia.api.business.service.BusinessService;
import com.localia.api.user.entity.User;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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

    @PatchMapping("/{businessId}/publication")
    public ResponseEntity<BusinessResponse> updatePublication(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @Valid @RequestBody UpdateBusinessPublicationRequest request
    ) {
        return ResponseEntity.ok(
                businessService.updatePublication(
                        businessId,
                        request.published(),
                        user
                )
        );
    }

    @PostMapping(
            value = "/{businessId}/logo",
            consumes = "multipart/form-data"
    )
    public ResponseEntity<BusinessResponse> uploadLogo(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.ok(
                businessService.updateLogo(user, businessId, file)
        );
    }

    @PostMapping(
            value = "/{businessId}/cover",
            consumes = "multipart/form-data"
    )
    public ResponseEntity<BusinessResponse> uploadCover(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.ok(
                businessService.updateCover(user, businessId, file)
        );
    }
}
