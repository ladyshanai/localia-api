package com.localia.api.catalog.service;

import com.localia.api.business.entity.Business;
import com.localia.api.business.exception.BusinessNotFoundException;
import com.localia.api.business.repository.BusinessRepository;
import com.localia.api.catalog.dto.CatalogResponse;
import com.localia.api.catalog.dto.CreateCatalogRequest;
import com.localia.api.catalog.dto.UpdateCatalogRequest;
import com.localia.api.catalog.entity.Catalog;
import com.localia.api.catalog.exception.CatalogNotFoundException;
import com.localia.api.catalog.mapper.CatalogMapper;
import com.localia.api.catalog.repository.CatalogRepository;
import com.localia.api.user.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CatalogService {

    private final CatalogRepository catalogRepository;
    private final BusinessRepository businessRepository;
    private final CatalogMapper catalogMapper;

    public CatalogService(
            CatalogRepository catalogRepository,
            BusinessRepository businessRepository,
            CatalogMapper catalogMapper
    ) {
        this.catalogRepository = catalogRepository;
        this.businessRepository = businessRepository;
        this.catalogMapper = catalogMapper;
    }

    @Transactional
    public CatalogResponse createCatalog(
            User user,
            Long businessId,
            CreateCatalogRequest request
    ) {
        Business business = findOwnedBusinessOrThrow(user, businessId);

        Catalog catalog = catalogMapper.toEntity(request);
        catalog.setBusiness(business);
        catalog.setActive(true);

        int displayOrder = catalogRepository
                .findTopByBusinessIdOrderByDisplayOrderDesc(businessId)
                .map(existingCatalog -> existingCatalog.getDisplayOrder() + 1)
                .orElse(0);

        catalog.setDisplayOrder(displayOrder);

        Catalog savedCatalog = catalogRepository.save(catalog);
        return catalogMapper.toResponse(savedCatalog);
    }

    @Transactional(readOnly = true)
    public List<CatalogResponse> getCatalogs(User user, Long businessId) {
        findOwnedBusinessOrThrow(user, businessId);

        List<Catalog> catalogs = catalogRepository.findAllByBusinessIdOrderByDisplayOrderAsc(businessId);
        return catalogMapper.toResponseList(catalogs);
    }

    @Transactional(readOnly = true)
    public CatalogResponse getCatalog(User user, Long businessId, Long catalogId) {
        findOwnedBusinessOrThrow(user, businessId);

        Catalog catalog = catalogRepository.findByIdAndBusinessId(catalogId, businessId)
                .orElseThrow(() -> new CatalogNotFoundException(catalogId));

        return catalogMapper.toResponse(catalog);
    }

    @Transactional
    public CatalogResponse updateCatalog(
            User user,
            Long businessId,
            Long catalogId,
            UpdateCatalogRequest request
    ) {
        findOwnedBusinessOrThrow(user, businessId);

        Catalog catalog = catalogRepository.findByIdAndBusinessId(catalogId, businessId)
                .orElseThrow(() -> new CatalogNotFoundException(catalogId));

        catalogMapper.updateEntityFromRequest(request, catalog);
        return catalogMapper.toResponse(catalog);
    }

    private Business findOwnedBusinessOrThrow(User user, Long businessId) {
        return businessRepository.findByIdAndOwnerId(businessId, user.getId())
                .orElseThrow(() -> new BusinessNotFoundException(businessId));
    }
}
