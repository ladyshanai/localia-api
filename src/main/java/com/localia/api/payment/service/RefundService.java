package com.localia.api.payment.service;

import com.localia.api.order.entity.CustomerOrder;
import com.localia.api.order.entity.OrderStatus;
import com.localia.api.order.exception.OrderNotFoundException;
import com.localia.api.order.repository.CustomerOrderRepository;
import com.localia.api.order.service.OrderChanged;
import com.localia.api.payment.client.MercadoPagoClient;
import com.localia.api.payment.client.MercadoPagoException;
import com.localia.api.payment.entity.Payment;
import com.localia.api.payment.entity.PaymentStatus;
import com.localia.api.payment.entity.Refund;
import com.localia.api.payment.entity.RefundStatus;
import com.localia.api.payment.exception.PaymentConflictException;
import com.localia.api.payment.repository.PaymentRepository;
import com.localia.api.payment.repository.RefundRepository;
import com.localia.api.team.service.BusinessAccessService;
import com.localia.api.user.entity.User;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.OffsetDateTime;

/** Reembolso total de un pedido. El pedido se cancela recién cuando Mercado Pago confirma la devolución. */
@Service
public class RefundService {

    private static final Logger log = LoggerFactory.getLogger(RefundService.class);

    private final RefundRepository refundRepository;
    private final PaymentRepository paymentRepository;
    private final CustomerOrderRepository orderRepository;
    private final BusinessAccessService accessService;
    private final PaymentService paymentService;
    private final PaymentAccountService accountService;
    private final MercadoPagoClient client;
    private final EntityManager entityManager;
    private final TransactionTemplate transaction;
    private final ApplicationEventPublisher events;

    public RefundService(
            RefundRepository refundRepository,
            PaymentRepository paymentRepository,
            CustomerOrderRepository orderRepository,
            BusinessAccessService accessService,
            PaymentService paymentService,
            PaymentAccountService accountService,
            MercadoPagoClient client,
            EntityManager entityManager,
            TransactionTemplate transaction,
            ApplicationEventPublisher events
    ) {
        this.refundRepository = refundRepository;
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.accessService = accessService;
        this.paymentService = paymentService;
        this.accountService = accountService;
        this.client = client;
        this.entityManager = entityManager;
        this.transaction = transaction;
        this.events = events;
    }

    private record Attempt(Long paymentId, Long accountId, String mpOrderId, String idempotencyKey) {
    }

    /** Solo el dueño. También sirve para reintentar uno que falló. */
    public void refund(User user, Long businessId, String orderCode) {
        Long refundId = transaction.execute(status -> {
            accessService.requireOwner(user, businessId);
            CustomerOrder order = paymentService.lockOrder(
                    orderRepository.findByCodeAndBusinessId(orderCode, businessId)
                            .orElseThrow(OrderNotFoundException::new)
                            .getId());
            Payment payment = paymentRepository
                    .findFirstByOrderIdAndStatusOrderById(order.getId(), PaymentStatus.APPROVED)
                    .orElseThrow(() -> new PaymentConflictException("Este pedido no tiene un pago para devolver."));

            switch (order.getStatus()) {
                case RECEIVED, IN_PREPARATION, READY, EXPIRED -> order.changeStatus(OrderStatus.REFUND_IN_PROGRESS);
                case REFUND_IN_PROGRESS -> {
                    // Reintento.
                }
                default -> throw new PaymentConflictException("Este pedido ya no se puede cancelar.");
            }

            Refund refund = refundRepository.findByPaymentId(payment.getId())
                    .orElseGet(() -> refundRepository.save(new Refund(payment)));
            entityManager.flush();
            entityManager.refresh(refund);
            if (refund.getStatus() == RefundStatus.FAILED) {
                refund.retry();
            }
            events.publishEvent(OrderChanged.of(order));
            return refund.getId();
        });
        attempt(refundId);
    }

    /** Los que quedaron sin respuesta, por ejemplo porque se cortó la conexión. */
    void attemptPending() {
        refundRepository.findIdsToAttempt(RefundStatus.PENDING, OffsetDateTime.now().minusMinutes(1), Limit.of(50))
                .forEach(id -> {
                    try {
                        attempt(id);
                    } catch (RuntimeException e) {
                        log.warn("No se pudo reintentar el reembolso {}: {}", id, e.getMessage());
                    }
                });
    }

    /** Se puede repetir sin riesgo: primero consulta si ya se devolvió, y repite la misma clave. */
    private void attempt(Long refundId) {
        Attempt attempt = transaction.execute(status -> {
            Refund refund = refundRepository.findById(refundId).orElseThrow();
            Payment payment = refund.getPayment();
            refund.markAttempted();
            return new Attempt(payment.getId(), payment.getAccount().getId(), payment.getMpOrderId(),
                    refund.getIdempotencyKey().toString());
        });

        try {
            paymentService.check(attempt.paymentId());
            if (isRefunded(attempt.paymentId())) {
                return;
            }
            accountService.call(attempt.accountId(), token -> {
                client.refundOrder(token, attempt.idempotencyKey(), attempt.mpOrderId());
                return null;
            });
            paymentService.check(attempt.paymentId());
        } catch (MercadoPagoException e) {
            log.warn("Reembolso {}: {}", refundId, e.getMessage());
            if (e.isRejection() && !e.hasCode("order_refund_already_in_process")
                    && !e.hasCode("order_already_refunded")) {
                fail(refundId, e);
            }
        }
    }

    private boolean isRefunded(Long paymentId) {
        return Boolean.TRUE.equals(transaction.execute(status -> {
            Payment payment = paymentRepository.findById(paymentId).orElseThrow();
            entityManager.refresh(payment);
            return payment.getStatus() == PaymentStatus.REFUNDED;
        }));
    }

    private void fail(Long refundId, MercadoPagoException reason) {
        transaction.executeWithoutResult(status -> {
            Refund refund = refundRepository.findById(refundId).orElseThrow();
            CustomerOrder order = paymentService.lockOrder(refund.getPayment().getOrder().getId());
            entityManager.refresh(refund);

            if (refund.getStatus() != RefundStatus.PENDING) {
                return;
            }
            refund.fail(reason.isUnauthorized()
                    ? "Mercado Pago ya no autoriza a Localia. Volvé a conectar tu cuenta e intentá de nuevo."
                    : "Mercado Pago rechazó la devolución. Revisá que tu cuenta tenga saldo disponible e intentá de nuevo.");
            // Un pago duplicado no tiene quién lo reintente a mano.
            if (order.getStatus() != OrderStatus.REFUND_IN_PROGRESS) {
                refund.retry();
            }
            events.publishEvent(OrderChanged.of(order));
        });
    }
}
