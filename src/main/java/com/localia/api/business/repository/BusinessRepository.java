package com.localia.api.business.repository;

import com.localia.api.business.entity.Business;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BusinessRepository extends JpaRepository<Business, Long> {

    Optional<Business> findBySlug(String slug);

    Optional<Business> findBySlugAndActiveTrueAndPublishedTrue(String slug);
}
