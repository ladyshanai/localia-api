package com.localia.api.payment.repository;

import com.localia.api.payment.entity.Refund;
import com.localia.api.payment.entity.RefundStatus;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RefundRepository extends JpaRepository<Refund, Long> {

    Optional<Refund> findByPaymentId(Long paymentId);

    List<Refund> findAllByPaymentIdIn(Collection<Long> paymentIds);

    @Query("""
            select r.id from Refund r
            where r.status = :status and (r.attemptedAt is null or r.attemptedAt < :before)
            order by r.id
            """)
    List<Long> findIdsToAttempt(RefundStatus status, OffsetDateTime before, Limit limit);
}
