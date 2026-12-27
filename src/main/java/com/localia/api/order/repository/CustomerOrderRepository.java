package com.localia.api.order.repository;

import com.localia.api.order.entity.CustomerOrder;
import com.localia.api.order.entity.OrderStatus;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {

    Optional<CustomerOrder> findByCode(String code);

    Optional<CustomerOrder> findByRequestId(UUID requestId);

    Optional<CustomerOrder> findByCodeAndBusinessId(String code, Long businessId);

    long countByTableIdAndStatusAndExpiresAtAfter(Long tableId, OrderStatus status, OffsetDateTime now);

    @Query("select o.id from CustomerOrder o where o.status = :status and o.expiresAt < :now order by o.expiresAt")
    List<Long> findExpiredIds(OrderStatus status, OffsetDateTime now, Limit limit);

    /** Lo que ve el local: solo pedidos que alguna vez se pagaron. */
    @Query("""
            select o from CustomerOrder o
            where o.business.id = :businessId
              and o.status in :statuses
              and exists (select 1 from Payment p where p.order = o and p.approvedAt is not null)
            order by o.id desc
            """)
    List<CustomerOrder> findPaid(Long businessId, Collection<OrderStatus> statuses, Limit limit);
}
