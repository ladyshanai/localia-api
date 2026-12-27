package com.localia.api.order.service;

import com.localia.api.team.service.BusinessAccessService;
import com.localia.api.user.entity.User;
import jakarta.annotation.PreDestroy;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Conexiones abiertas de las pantallas de pedidos. Solo avisa que algo cambió: la pantalla vuelve a pedir
 * la lista, así nunca muestra algo distinto de lo guardado.
 * <p>
 * Los avisos llegan a las pantallas conectadas a esta misma instancia de la API. Si hubiera más de una,
 * las otras se enteran con la recarga periódica de la pantalla.
 */
@Service
public class OrderStreamService {

    /** Al vencer, la pantalla se reconecta y se vuelve a comprobar que tenga acceso. */
    private static final Duration MAX_DURATION = Duration.ofMinutes(30);

    private final BusinessAccessService accessService;
    private final Map<Long, Set<SseEmitter>> emitters = new ConcurrentHashMap<>();
    /** Una pantalla con mala conexión no demora a las demás ni al pago que disparó el aviso. */
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public OrderStreamService(BusinessAccessService accessService) {
        this.accessService = accessService;
    }

    public SseEmitter open(User user, Long businessId) {
        accessService.requireMember(user, businessId);

        SseEmitter emitter = new SseEmitter(MAX_DURATION.toMillis());
        emitter.onCompletion(() -> remove(businessId, emitter));
        emitter.onTimeout(emitter::complete);
        emitter.onError(error -> remove(businessId, emitter));
        emitters.compute(businessId, (id, open) -> {
            Set<SseEmitter> result = open == null ? ConcurrentHashMap.newKeySet() : open;
            result.add(emitter);
            return result;
        });
        send(businessId, emitter, SseEmitter.event().name("connected").data(""));
        return emitter;
    }

    /** Recién cuando el cambio quedó guardado. */
    @TransactionalEventListener
    public void onOrderChanged(OrderChanged change) {
        emitters.getOrDefault(change.businessId(), Set.of()).forEach(emitter -> executor.execute(
                () -> send(change.businessId(), emitter, SseEmitter.event().name("changed").data(""))));
    }

    /** Mantiene abierta la conexión y permite detectar las que se cortaron. */
    @Scheduled(fixedRateString = "PT20S")
    public void heartbeat() {
        emitters.forEach((businessId, open) -> open.forEach(emitter -> executor.execute(
                () -> send(businessId, emitter, SseEmitter.event().comment("")))));
    }

    /** Sin esto, apagar la API esperaría a que se cierren todas las pantallas. */
    @EventListener(ContextClosedEvent.class)
    public void closeAll() {
        emitters.values().forEach(open -> open.forEach(SseEmitter::complete));
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }

    private void send(Long businessId, SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
        } catch (IOException | IllegalStateException e) {
            // Se cerró la pantalla o se cortó internet: se reconecta sola.
            remove(businessId, emitter);
        }
    }

    private void remove(Long businessId, SseEmitter emitter) {
        emitters.computeIfPresent(businessId, (id, open) -> {
            open.remove(emitter);
            return open.isEmpty() ? null : open;
        });
    }
}
