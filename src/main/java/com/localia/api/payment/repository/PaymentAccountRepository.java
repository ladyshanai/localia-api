package com.localia.api.payment.repository;

import com.localia.api.payment.entity.PaymentAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface PaymentAccountRepository extends JpaRepository<PaymentAccount, Long> {

    Optional<PaymentAccount> findByMpUserId(String mpUserId);

    @Query("""
            select a.id from PaymentAccount a
            where a.refreshToken is not null and a.revoked = false and a.renewalFailed = false
              and a.expiresAt < :before
            """)
    List<Long> findRenewableIds(OffsetDateTime before);
}
