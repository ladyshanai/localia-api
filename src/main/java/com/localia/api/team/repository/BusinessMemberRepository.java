package com.localia.api.team.repository;

import com.localia.api.team.entity.BusinessMember;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BusinessMemberRepository extends JpaRepository<BusinessMember, Long> {

    @EntityGraph(attributePaths = "business")
    Optional<BusinessMember> findByBusinessIdAndUserId(Long businessId, Long userId);

    @EntityGraph(attributePaths = "business")
    List<BusinessMember> findAllByUserIdOrderByBusinessIdAsc(Long userId);

    @EntityGraph(attributePaths = "user")
    List<BusinessMember> findAllByBusinessIdOrderByIdAsc(Long businessId);

    Optional<BusinessMember> findByIdAndBusinessId(Long id, Long businessId);

    boolean existsByBusinessIdAndUserId(Long businessId, Long userId);
}
