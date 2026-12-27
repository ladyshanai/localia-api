package com.localia.api.order.service;

import com.localia.api.order.dto.BusinessOrderResponse;
import com.localia.api.order.entity.CustomerOrder;
import com.localia.api.order.entity.OrderStatus;
import com.localia.api.order.exception.OrderConflictException;
import com.localia.api.order.exception.OrderNotFoundException;
import com.localia.api.order.repository.CustomerOrderRepository;
import com.localia.api.payment.entity.Payment;
import com.localia.api.payment.entity.PaymentStatus;
import com.localia.api.payment.entity.Refund;
import com.localia.api.payment.repository.PaymentRepository;
import com.localia.api.payment.repository.RefundRepository;
import com.localia.api.team.service.BusinessAccessService;
import com.localia.api.user.entity.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Pedidos pagados que ve el local. */
@Service
public class BusinessOrderService {

    private final CustomerOrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final BusinessAccessService accessService;
    private final EntityManager entityManager;

    public BusinessOrderService(
            CustomerOrderRepository orderRepository,
            PaymentRepository paymentRepository,
            RefundRepository refundRepository,
            BusinessAccessService accessService,
            EntityManager entityManager
    ) {
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.accessService = accessService;
        this.entityManager = entityManager;
    }

    /** Los últimos 100, del más nuevo al más viejo. */
    @Transactional(readOnly = true)
    public List<BusinessOrderResponse> getOrders(User user, Long businessId) {
        accessService.requireMember(user, businessId);

        List<CustomerOrder> orders = orderRepository.findPaid(businessId, Limit.of(100));
        Map<Long, List<Payment>> payments = paymentRepository
                .findAllByOrderIdInOrderById(orders.stream().map(CustomerOrder::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(payment -> payment.getOrder().getId()));
        Map<Long, String> problems = refundRepository
                .findAllByPaymentIdIn(payments.values().stream().flatMap(List::stream).map(Payment::getId).toList())
                .stream()
                .filter(refund -> refund.getProblem() != null)
                .collect(Collectors.toMap(refund -> refund.getPayment().getId(), Refund::getProblem));

        return orders.stream().map(order -> toResponse(order, payments.get(order.getId()), problems)).toList();
    }

    /** Acepta un pedido cuyo pago se acreditó tarde. */
    @Transactional
    public void accept(User user, Long businessId, String code) {
        accessService.requireMember(user, businessId);
        CustomerOrder order = orderRepository.findByCodeAndBusinessId(code, businessId)
                .orElseThrow(OrderNotFoundException::new);
        entityManager.refresh(order, LockModeType.PESSIMISTIC_WRITE);

        if (order.getStatus() != OrderStatus.EXPIRED || paymentRepository
                .findFirstByOrderIdAndStatusOrderById(order.getId(), PaymentStatus.APPROVED).isEmpty()) {
            throw new OrderConflictException("Este pedido ya no está esperando una decisión.");
        }
        order.changeStatus(OrderStatus.RECEIVED);
    }

    private BusinessOrderResponse toResponse(CustomerOrder order, List<Payment> payments, Map<Long, String> problems) {
        OffsetDateTime paidAt = payments.stream().map(Payment::getApprovedAt).filter(Objects::nonNull)
                .min(OffsetDateTime::compareTo).orElse(null);
        String problem = payments.stream().map(payment -> problems.get(payment.getId())).filter(Objects::nonNull)
                .findFirst().orElse(null);

        return BusinessOrderResponse.from(
                order,
                paidAt,
                order.getStatus() == OrderStatus.EXPIRED && has(payments, PaymentStatus.APPROVED),
                problem,
                has(payments, PaymentStatus.CHARGED_BACK)
        );
    }

    private boolean has(List<Payment> payments, PaymentStatus status) {
        return payments.stream().anyMatch(payment -> payment.getStatus() == status);
    }
}
