package com.localia.api.payment.repository;

import com.localia.api.payment.entity.TrialIdentity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface TrialIdentityRepository extends JpaRepository<TrialIdentity, Long> {

    @EntityGraph(attributePaths = "grant")
    List<TrialIdentity> findAllByFingerprintIn(Collection<String> fingerprints);
}
