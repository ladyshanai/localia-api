package com.localia.api.team.repository;

import com.localia.api.team.entity.BusinessInvitation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BusinessInvitationRepository extends JpaRepository<BusinessInvitation, Long> {

    List<BusinessInvitation> findAllByEmail(String email);

    List<BusinessInvitation> findAllByBusinessIdOrderByIdAsc(Long businessId);

    Optional<BusinessInvitation> findByIdAndBusinessId(Long id, Long businessId);

    boolean existsByBusinessIdAndEmail(Long businessId, String email);
}
