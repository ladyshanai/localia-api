package com.localia.api.payment.repository;

import com.localia.api.payment.entity.Payment;
import com.localia.api.payment.entity.PaymentStatus;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findFirstByOrderIdOrderByIdDesc(Long orderId);

    Optional<Payment> findFirstByOrderIdAndStatusOrderById(Long orderId, PaymentStatus status);

    List<Payment> findAllByOrderIdInOrderById(Collection<Long> orderIds);

    boolean existsByOrderIdAndStatusAndIdNot(Long orderId, PaymentStatus status, Long id);

    @Query("select p.id from Payment p where p.mpOrderId = :mpOrderId")
    Optional<Long> findIdByMpOrderId(String mpOrderId);

    @Query("""
            select p.id from Payment p
            where p.mpOrderId is not null and p.status in :statuses
              and p.checkedAt < :checkedBefore and p.createdAt > :createdAfter
            order by p.checkedAt
            """)
    List<Long> findIdsToCheck(
            Collection<PaymentStatus> statuses,
            OffsetDateTime checkedBefore,
            OffsetDateTime createdAfter,
            Limit limit
    );
}
