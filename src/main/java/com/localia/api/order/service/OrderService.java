package com.localia.api.order.service;

import com.localia.api.business.entity.Business;
import com.localia.api.order.dto.CreateOrderRequest;
import com.localia.api.order.dto.OrderLineRequest;
import com.localia.api.order.dto.PublicOrderResponse;
import com.localia.api.order.dto.QuoteRequest;
import com.localia.api.order.dto.QuoteResponse;
import com.localia.api.order.entity.CustomerOrder;
import com.localia.api.order.entity.OrderItem;
import com.localia.api.order.entity.OrderStatus;
import com.localia.api.order.exception.OrderConflictException;
import com.localia.api.order.exception.OrderNotFoundException;
import com.localia.api.order.repository.CustomerOrderRepository;
import com.localia.api.publicmenu.exception.PublicMenuNotFoundException;
import com.localia.api.payment.entity.Payment;
import com.localia.api.payment.repository.PaymentRepository;
import com.localia.api.table.entity.DiningTable;
import com.localia.api.table.exception.TableNotFoundException;
import com.localia.api.table.repository.DiningTableRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Pedidos que hace el cliente desde su mesa, sin registrarse. */
@Service
public class OrderService {

    static final int MAX_UNPAID_PER_TABLE = 15;

    private final CustomerOrderRepository orderRepository;
    private final DiningTableRepository tableRepository;
    private final OrderPricer pricer;
    private final PaymentRepository paymentRepository;

    public OrderService(
            CustomerOrderRepository orderRepository,
            DiningTableRepository tableRepository,
            OrderPricer pricer,
            PaymentRepository paymentRepository
    ) {
        this.orderRepository = orderRepository;
        this.tableRepository = tableRepository;
        this.pricer = pricer;
        this.paymentRepository = paymentRepository;
    }

    /** Calcula el carrito sin guardar nada. */
    @Transactional(readOnly = true)
    public QuoteResponse quote(String tableCode, QuoteRequest request) {
        List<PricedLine> lines = price(findTable(tableCode), request.lines());

        BigDecimal total = lines.stream()
                .filter(line -> line.problem() == null)
                .map(PricedLine::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new QuoteResponse(
                lines.stream()
                        .map(line -> line.problem() == null
                                ? new QuoteResponse.Line(line.unitPrice(), line.total(), null)
                                : new QuoteResponse.Line(null, null, line.problem()))
                        .toList(),
                total
        );
    }

    @Transactional
    public PublicOrderResponse createOrder(String tableCode, CreateOrderRequest request) {
        DiningTable table = findTable(tableCode);

        Optional<CustomerOrder> repeated = orderRepository.findByRequestId(request.requestId());
        if (repeated.isPresent()) {
            if (!repeated.get().getTable().getId().equals(table.getId())) {
                throw new OrderConflictException("No pudimos confirmar el pedido. Intentá de nuevo.");
            }
            return toResponse(repeated.get());
        }

        if (!table.getBusiness().acceptsOrders()) {
            throw new OrderConflictException("Este local todavía no recibe pedidos por Localia.");
        }
        // Los pedidos se crean sin iniciar sesión: el tope evita que alguien llene la mesa de pedidos falsos.
        if (orderRepository.countByTableIdAndStatusAndExpiresAtAfter(
                table.getId(), OrderStatus.PENDING_PAYMENT, OffsetDateTime.now()) >= MAX_UNPAID_PER_TABLE) {
            throw new OrderConflictException(
                    "Esta mesa tiene demasiados pedidos sin pagar. Esperá unos minutos e intentá de nuevo.");
        }

        CustomerOrder order = new CustomerOrder(table, request.requestId());
        for (PricedLine line : price(table, request.lines())) {
            if (line.problem() != null) {
                String name = line.item() == null ? "Un producto" : line.item().getName();
                throw new OrderConflictException(name + ": " + line.problem());
            }
            OrderItem item = new OrderItem(order, line.item(), line.unitPrice(), line.quantity(), line.note());
            line.choices().forEach(choice -> item.addOption(choice.group(), choice.option()));
            order.addItem(item);
        }

        if (order.getTotal().signum() <= 0) {
            throw new OrderConflictException("El total del pedido tiene que ser mayor a cero.");
        }
        if (order.getTotal().compareTo(request.expectedTotal()) != 0) {
            throw new OrderConflictException("Los precios cambiaron. Revisá el nuevo total antes de confirmar.");
        }

        return toResponse(orderRepository.save(order));
    }

    @Transactional(readOnly = true)
    public PublicOrderResponse getOrder(String code) {
        return orderRepository.findByCode(code)
                .map(this::toResponse)
                .orElseThrow(OrderNotFoundException::new);
    }

    private PublicOrderResponse toResponse(CustomerOrder order) {
        return PublicOrderResponse.from(
                order,
                paymentRepository.findFirstByOrderIdOrderByIdDesc(order.getId()).map(Payment::getStatus).orElse(null)
        );
    }

    private List<PricedLine> price(DiningTable table, List<OrderLineRequest> lines) {
        Long businessId = table.getBusiness().getId();
        return lines.stream().map(line -> pricer.price(businessId, line)).toList();
    }

    private DiningTable findTable(String code) {
        DiningTable table = tableRepository.findByCodeAndActiveTrue(code)
                .orElseThrow(TableNotFoundException::new);
        Business business = table.getBusiness();

        if (!business.isActive() || !business.isPublished()) {
            throw new PublicMenuNotFoundException();
        }
        return table;
    }
}
