package com.localia.api.payment.service;

import com.localia.api.business.entity.Business;
import com.localia.api.order.entity.CustomerOrder;
import com.localia.api.order.entity.OrderItem;
import com.localia.api.order.entity.OrderItemOption;
import com.localia.api.order.entity.OrderStatus;
import com.localia.api.order.exception.OrderNotFoundException;
import com.localia.api.order.repository.CustomerOrderRepository;
import com.localia.api.order.service.OrderChanged;
import com.localia.api.payment.client.MercadoPagoClient;
import com.localia.api.payment.client.MercadoPagoException;
import com.localia.api.payment.client.MercadoPagoOrder;
import com.localia.api.payment.config.MercadoPagoProperties;
import com.localia.api.payment.entity.Payment;
import com.localia.api.payment.entity.PaymentStatus;
import com.localia.api.payment.entity.Refund;
import com.localia.api.payment.exception.PaymentConflictException;
import com.localia.api.payment.repository.PaymentRepository;
import com.localia.api.payment.repository.RefundRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Pagos de los pedidos. Un pedido solo se da por pagado con lo que responde Mercado Pago al consultarlo:
 * los avisos y la vuelta del cliente únicamente disparan esa consulta.
 * <p>
 * Los llamados a Mercado Pago van siempre fuera de las transacciones, y cada cambio se aplica con el
 * pedido bloqueado y vuelto a leer, porque pueden llegar varios avisos a la vez.
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final Duration MIN_TIME_TO_PAY = Duration.ofMinutes(2);
    private static final Duration CREATION_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration CUSTOMER_CHECK_INTERVAL = Duration.ofSeconds(3);
    private static final Limit BATCH = Limit.of(50);
    /** Las órdenes del ambiente de pruebas empiezan así. */
    private static final String TEST_ORDER_PREFIX = "ORDTST";

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final CustomerOrderRepository orderRepository;
    private final PaymentAccountService accountService;
    private final TrialService trialService;
    private final MercadoPagoClient client;
    private final MercadoPagoProperties properties;
    private final EntityManager entityManager;
    private final TransactionTemplate transaction;
    private final ApplicationEventPublisher events;
    private final String webUrl;

    public PaymentService(
            PaymentRepository paymentRepository,
            RefundRepository refundRepository,
            CustomerOrderRepository orderRepository,
            PaymentAccountService accountService,
            TrialService trialService,
            MercadoPagoClient client,
            MercadoPagoProperties properties,
            EntityManager entityManager,
            TransactionTemplate transaction,
            ApplicationEventPublisher events,
            @Value("${app.web-url:http://localhost:4200}") String webUrl
    ) {
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.orderRepository = orderRepository;
        this.accountService = accountService;
        this.trialService = trialService;
        this.client = client;
        this.properties = properties;
        this.entityManager = entityManager;
        this.transaction = transaction;
        this.events = events;
        this.webUrl = webUrl.replaceAll("/+$", "");
    }

    private record NewPayment(Long orderId, Long paymentId, Long accountId, UUID reference, Map<String, Object> body) {
    }

    private record PaymentRef(Long accountId, String mpOrderId) {
    }

    /** Devuelve la página de Mercado Pago donde el cliente paga el pedido. */
    public String startCheckout(String orderCode) {
        // El intento anterior pudo haber sido rechazado o pagado.
        checkForCustomer(orderCode);

        Object prepared = transaction.execute(status -> prepare(orderCode));
        if (prepared instanceof String checkoutUrl) {
            return checkoutUrl;
        }
        NewPayment payment = (NewPayment) prepared;

        try {
            MercadoPagoOrder created = accountService.call(payment.accountId(), token -> {
                MercadoPagoOrder order =
                        client.createOrder(token, payment.reference().toString(), payment.body());
                if (order.checkoutUrl() == null) {
                    throw new MercadoPagoException(0, "la orden no tiene página de pago");
                }
                if (properties.isTestMode() && !order.id().startsWith(TEST_ORDER_PREFIX)) {
                    client.cancelOrder(token, UUID.randomUUID().toString(), order.id());
                    throw new IllegalStateException("MP_TEST_ACCESS_TOKEN no es del ambiente de pruebas.");
                }
                return order;
            });

            transaction.executeWithoutResult(status -> {
                lockOrder(payment.orderId());
                Payment saved = reload(payment.paymentId());
                if (saved.getStatus() != PaymentStatus.CREATING) {
                    throw new PaymentConflictException("No pudimos preparar el pago. Intentá de nuevo.");
                }
                saved.open(created.id(), created.checkoutUrl());
            });
            return created.checkoutUrl();
        } catch (RuntimeException e) {
            // Si Mercado Pago llegó a crear la orden, nadie conoce su enlace: no se puede pagar.
            transaction.executeWithoutResult(status -> {
                lockOrder(payment.orderId());
                Payment saved = reload(payment.paymentId());
                if (saved.getStatus() == PaymentStatus.CREATING) {
                    saved.changeStatus(PaymentStatus.FAILED);
                }
            });
            throw e;
        }
    }

    /** Consulta el pago cuando el cliente mira su pedido, por si el aviso no llegó. */
    public void checkForCustomer(String orderCode) {
        CustomerOrder order = orderRepository.findByCode(orderCode).orElseThrow(OrderNotFoundException::new);
        paymentRepository.findFirstByOrderIdOrderByIdDesc(order.getId())
                .filter(payment -> payment.getStatus().isPending() && payment.getMpOrderId() != null)
                .filter(payment -> payment.getCheckedAt()
                        .isBefore(OffsetDateTime.now().minus(CUSTOMER_CHECK_INTERVAL)))
                .ifPresent(payment -> {
                    try {
                        check(payment.getId());
                    } catch (MercadoPagoException e) {
                        log.warn("No se pudo consultar el pago {}: {}", payment.getId(), e.getMessage());
                    }
                });
    }

    /** Aviso de Mercado Pago. Las órdenes que no conocemos se ignoran. */
    void checkByMpOrderId(String mpOrderId) {
        paymentRepository.findIdByMpOrderId(mpOrderId).ifPresent(this::check);
    }

    /** Consulta el pago en Mercado Pago y aplica lo que haya cambiado. */
    void check(Long paymentId) {
        PaymentRef ref = transaction.execute(status -> {
            Payment payment = paymentRepository.findById(paymentId).orElseThrow();
            payment.markChecked();
            return new PaymentRef(payment.getAccount().getId(), payment.getMpOrderId());
        });
        MercadoPagoOrder current = accountService.call(ref.accountId(), token -> client.getOrder(token, ref.mpOrderId()));
        transaction.executeWithoutResult(status -> apply(paymentId, current));
    }

    /** Por si algún aviso se perdió. */
    void checkPending() {
        OffsetDateTime now = OffsetDateTime.now();
        forEach(paymentRepository.findIdsToCheck(
                List.of(PaymentStatus.OPEN, PaymentStatus.PROCESSING),
                now.minusMinutes(2),
                now.minusDays(3),
                BATCH
        ), "consultar el pago", this::check);
    }

    void expireOrders() {
        forEach(orderRepository.findExpiredIds(OrderStatus.PENDING_PAYMENT, OffsetDateTime.now(), BATCH),
                "vencer el pedido", this::expire);
    }

    private void expire(Long orderId) {
        Optional<Payment> payment = paymentRepository.findFirstByOrderIdOrderByIdDesc(orderId)
                .filter(it -> it.getStatus().isPending() && it.getMpOrderId() != null);

        if (payment.isPresent()) {
            Long paymentId = payment.get().getId();
            check(paymentId);
            // Se cancela también en Mercado Pago, para que no se pueda pagar más tarde.
            PaymentRef open = transaction.execute(status -> {
                Payment current = reload(paymentId);
                return current.getStatus() == PaymentStatus.OPEN
                        ? new PaymentRef(current.getAccount().getId(), current.getMpOrderId())
                        : null;
            });
            if (open != null) {
                try {
                    accountService.call(open.accountId(), token -> {
                        client.cancelOrder(token, UUID.randomUUID().toString(), open.mpOrderId());
                        return null;
                    });
                } catch (MercadoPagoException e) {
                    log.warn("No se pudo cancelar el pago {}: {}", paymentId, e.getMessage());
                }
                check(paymentId);
            }
        }

        transaction.executeWithoutResult(status -> {
            CustomerOrder order = lockOrder(orderId);
            if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
                order.changeStatus(OrderStatus.EXPIRED);
            }
        });
    }

    /** El enlace de pago si ya hay uno abierto; si no, los datos para crear uno nuevo. */
    private Object prepare(String orderCode) {
        CustomerOrder order = lockOrder(
                orderRepository.findByCode(orderCode).orElseThrow(OrderNotFoundException::new).getId());
        OffsetDateTime now = OffsetDateTime.now();

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new PaymentConflictException("Este pedido ya no se puede pagar.");
        }
        Duration timeLeft = Duration.between(now, order.getExpiresAt());
        if (timeLeft.compareTo(MIN_TIME_TO_PAY) < 0) {
            throw new PaymentConflictException("Se terminó el tiempo para pagar este pedido. Hacelo de nuevo.");
        }

        Payment last = paymentRepository.findFirstByOrderIdOrderByIdDesc(order.getId())
                .map(payment -> reload(payment.getId()))
                .orElse(null);
        if (last != null) {
            switch (last.getStatus()) {
                case OPEN -> {
                    return last.getCheckoutUrl();
                }
                case FAILED -> {
                    // Se puede intentar de nuevo.
                }
                case CREATING -> {
                    if (last.getCreatedAt().isAfter(now.minus(CREATION_TIMEOUT))) {
                        throw new PaymentConflictException("Estamos preparando tu pago. Probá de nuevo en unos segundos.");
                    }
                    last.changeStatus(PaymentStatus.FAILED);
                }
                default -> throw new PaymentConflictException("Mercado Pago está revisando tu pago. No vuelvas a pagar.");
            }
        }

        Business business = order.getBusiness();
        if (!business.acceptsOrders()) {
            throw new PaymentConflictException("El local no puede recibir pagos en este momento.");
        }

        Payment payment = paymentRepository.save(new Payment(
                order, business.getPaymentAccount(), trialService.feeFor(business, order.getTotal())));
        return new NewPayment(
                order.getId(), payment.getId(), payment.getAccount().getId(), payment.getReference(),
                toRequest(payment, timeLeft)
        );
    }

    private Map<String, Object> toRequest(Payment payment, Duration timeLeft) {
        CustomerOrder order = payment.getOrder();
        String returnUrl = webUrl + "/mesa/" + order.getTable().getCode() + "/pedido/" + order.getCode();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "online");
        body.put("processing_mode", "manual");
        body.put("total_amount", money(payment.getAmount()));
        body.put("external_reference", payment.getReference().toString());
        body.put("expiration_time", "PT" + timeLeft.toSeconds() + "S");
        if (payment.getMarketplaceFee().signum() > 0) {
            body.put("marketplace_fee", money(payment.getMarketplaceFee()));
        }
        body.put("items", order.getItems().stream()
                .map(item -> Map.of(
                        "title", title(item),
                        "unit_price", money(item.getUnitPrice()),
                        "quantity", item.getQuantity()
                ))
                .toList());
        body.put("config", Map.of(
                "online", Map.of(
                        "success_url", returnUrl,
                        "failure_url", returnUrl,
                        "pending_url", returnUrl,
                        "auto_return", "approved"
                ),
                // Rapipago y similares pueden tardar días: no sirven para pedir desde la mesa.
                "payment_method", Map.of("not_allowed_types", List.of("ticket"))
        ));
        return body;
    }

    private String title(OrderItem item) {
        String options = item.getOptions().stream().map(OrderItemOption::getName).collect(Collectors.joining(", "));
        String title = options.isEmpty() ? item.getName() : item.getName() + " (" + options + ")";
        return title.length() > 250 ? title.substring(0, 250) : title;
    }

    private String money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
    }

    private void apply(Long paymentId, MercadoPagoOrder current) {
        CustomerOrder order = lockOrder(paymentRepository.findById(paymentId).orElseThrow().getOrder().getId());
        Payment payment = reload(paymentId);
        PaymentStatus before = payment.getStatus();

        if (before == PaymentStatus.REFUNDED) {
            return;
        }
        if (!matches(payment, current)) {
            log.error("El pago {} no coincide con la orden {} de Mercado Pago", paymentId, current.id());
            if (before.isPending()) {
                payment.changeStatus(PaymentStatus.MISMATCH);
            }
            return;
        }

        switch (current.status()) {
            case "processed" -> approve(order, payment);
            case "refunded" -> refund(order, payment);
            case "charged_back" -> payment.changeStatus(PaymentStatus.CHARGED_BACK);
            // Una respuesta vieja no puede deshacer un pago ya acreditado.
            case "processing", "action_required" -> changeIfPending(payment, PaymentStatus.PROCESSING);
            case "failed", "canceled", "expired" -> changeIfPending(payment, PaymentStatus.FAILED);
            case "created" -> {
                // Todavía no pagó.
            }
            default -> log.warn("Estado desconocido de Mercado Pago en el pago {}: {}", paymentId, current.status());
        }
        if (payment.getStatus() != before) {
            events.publishEvent(OrderChanged.of(order));
        }
    }

    private boolean matches(Payment payment, MercadoPagoOrder current) {
        return payment.getMpOrderId().equals(current.id())
                && payment.getAccount().getMpUserId().equals(current.userId())
                && payment.getReference().toString().equals(current.externalReference())
                && (current.currency() == null || "ARS".equals(current.currency()))
                && current.totalAmount() != null && payment.getAmount().compareTo(current.totalAmount()) == 0
                && (!"processed".equals(current.status())
                || current.paidAmount() != null && current.paidAmount().compareTo(payment.getAmount()) >= 0);
    }

    private void changeIfPending(Payment payment, PaymentStatus status) {
        if (payment.getStatus().isPending()) {
            payment.changeStatus(status);
        }
    }

    private void approve(CustomerOrder order, Payment payment) {
        if (payment.getStatus() == PaymentStatus.APPROVED || payment.getStatus() == PaymentStatus.CHARGED_BACK) {
            return;
        }
        payment.changeStatus(PaymentStatus.APPROVED);

        if (paymentRepository.existsByOrderIdAndStatusAndIdNot(order.getId(), PaymentStatus.APPROVED, payment.getId())
                || order.getStatus() == OrderStatus.CANCELED) {
            log.warn("El pedido {} se pagó dos veces: se devuelve el pago {}", order.getId(), payment.getId());
            refundRepository.save(new Refund(payment));
        } else if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
            order.changeStatus(OrderStatus.RECEIVED);
        }
        // Si ya venció, sigue vencido: el local decide si lo acepta o lo devuelve.
    }

    /** También cubre los reembolsos que el dueño hace directamente en Mercado Pago. */
    private void refund(CustomerOrder order, Payment payment) {
        payment.changeStatus(PaymentStatus.REFUNDED);
        refundRepository.findByPaymentId(payment.getId())
                .orElseGet(() -> refundRepository.save(new Refund(payment)))
                .confirm();

        if (!paymentRepository.existsByOrderIdAndStatusAndIdNot(
                order.getId(), PaymentStatus.APPROVED, payment.getId())) {
            order.changeStatus(OrderStatus.CANCELED);
        }
    }

    /** Vuelve a leer la fila: otro aviso pudo cambiarla desde que se cargó. */
    CustomerOrder lockOrder(Long id) {
        CustomerOrder order = orderRepository.findById(id).orElseThrow();
        entityManager.refresh(order, LockModeType.PESSIMISTIC_WRITE);
        return order;
    }

    private Payment reload(Long id) {
        Payment payment = paymentRepository.findById(id).orElseThrow();
        entityManager.refresh(payment);
        return payment;
    }

    private void forEach(List<Long> ids, String action, Consumer<Long> task) {
        for (Long id : ids) {
            try {
                task.accept(id);
            } catch (RuntimeException e) {
                log.warn("No se pudo {} {}: {}", action, id, e.getMessage());
            }
        }
    }
}
