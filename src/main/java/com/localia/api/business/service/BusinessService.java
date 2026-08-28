package com.localia.api.business.service;

import com.localia.api.business.dto.BusinessResponse;
import com.localia.api.business.dto.CreateBusinessRequest;
import com.localia.api.business.dto.UpdateBusinessRequest;
import com.localia.api.business.entity.Business;
import com.localia.api.business.exception.BusinessNotFoundException;
import com.localia.api.business.mapper.BusinessMapper;
import com.localia.api.business.repository.BusinessRepository;
import com.localia.api.user.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class BusinessService {

    private final BusinessRepository businessRepository;
    private final BusinessMapper businessMapper;

    public BusinessService(
            BusinessRepository businessRepository,
            BusinessMapper businessMapper
    ) {
        this.businessRepository = businessRepository;
        this.businessMapper = businessMapper;
    }

    @Transactional
    public BusinessResponse createBusiness(User owner, CreateBusinessRequest request) {
        Business business = businessMapper.toEntity(request);
        business.setOwner(owner);
        business.setName(request.name().trim());
        business.setSlug(generateUniqueSlug(request.name(), null));
        business.setBusinessType(request.businessType().trim());

        Business savedBusiness = businessRepository.save(business);
        return businessMapper.toResponse(savedBusiness);
    }

    @Transactional(readOnly = true)
    public List<BusinessResponse> getBusinessesForOwner(User owner) {
        return businessRepository.findAllByOwnerId(owner.getId())
                .stream()
                .map(businessMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public BusinessResponse getBusinessForOwner(User owner, Long businessId) {
        Business business = findOwnedBusinessOrThrow(owner.getId(), businessId);
        return businessMapper.toResponse(business);
    }

    @Transactional
    public BusinessResponse updateBusiness(User owner, Long businessId, UpdateBusinessRequest request) {
        Business business = findOwnedBusinessOrThrow(owner.getId(), businessId);

        if (request.name() != null && !request.name().isBlank()) {
            String trimmedName = request.name().trim();
            if (!trimmedName.equals(business.getName())) {
                business.setName(trimmedName);
                business.setSlug(generateUniqueSlug(trimmedName, business.getId()));
            }
        }

        if (request.description() != null) {
            business.setDescription(request.description());
        }

        if (request.businessType() != null && !request.businessType().isBlank()) {
            business.setBusinessType(request.businessType().trim());
        }

        if (request.phone() != null) {
            business.setPhone(request.phone());
        }

        if (request.whatsapp() != null) {
            business.setWhatsapp(request.whatsapp());
        }

        if (request.address() != null) {
            business.setAddress(request.address());
        }

        if (request.primaryColor() != null) {
            business.setPrimaryColor(request.primaryColor());
        }

        if (request.secondaryColor() != null) {
            business.setSecondaryColor(request.secondaryColor());
        }

        if (request.published() != null) {
            business.setPublished(request.published());
            if (request.published() && business.getPublishedAt() == null) {
                business.setPublishedAt(OffsetDateTime.now());
            }
            if (!request.published()) {
                business.setPublishedAt(null);
            }
        }

        return businessMapper.toResponse(business);
    }

    private Business findOwnedBusinessOrThrow(Long ownerId, Long businessId) {
        return businessRepository.findByIdAndOwnerId(businessId, ownerId)
                .orElseThrow(() -> new BusinessNotFoundException(businessId));
    }

    private String generateUniqueSlug(String name, Long currentBusinessId) {
        String base = normalizeSlug(name);
        if (base.isBlank()) {
            base = "business";
        }

        String candidate = base;
        long counter = 1;

        while (true) {
            Optional<Business> existingBusiness = businessRepository.findBySlug(candidate);

            if (existingBusiness.isEmpty()
                    || (currentBusinessId != null
                    && existingBusiness.get().getId() != null
                    && existingBusiness.get().getId().equals(currentBusinessId))) {
                return candidate;
            }

            candidate = base + "-" + counter;
            counter++;
        }
    }

    private String normalizeSlug(String value) {
        if (value == null) {
            return "";
        }

        String normalized = Normalizer.normalize(
                value,
                Normalizer.Form.NFD
        );

        return normalized
                .replaceAll("\\p{M}", "")
                .trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }
}
