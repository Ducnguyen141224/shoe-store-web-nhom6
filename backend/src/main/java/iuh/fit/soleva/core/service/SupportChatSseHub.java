package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.SupportChatDtos.ChatStreamEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@Component
public class SupportChatSseHub implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(SupportChatSseHub.class);
    private static final long EMITTER_TIMEOUT_MS = 30 * 60 * 1000L;

    private final Map<Long, Set<SseEmitter>> customerEmitters = new ConcurrentHashMap<>();
    private final Set<SseEmitter> adminEmitters = new CopyOnWriteArraySet<>();

    public SseEmitter subscribeCustomer(Long customerId) {
        SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT_MS);
        Set<SseEmitter> group = customerEmitters.computeIfAbsent(customerId, key -> new CopyOnWriteArraySet<>());
        group.add(emitter);
        Runnable cleanup = () -> removeCustomerEmitter(customerId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(ex -> cleanup.run());
        sendSafe(emitter, "connected", Map.of("role", "CUSTOMER"), cleanup);
        return emitter;
    }

    public SseEmitter subscribeAdmin() {
        SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT_MS);
        adminEmitters.add(emitter);
        Runnable cleanup = () -> adminEmitters.remove(emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(ex -> cleanup.run());
        sendSafe(emitter, "connected", Map.of("role", "ADMIN"), cleanup);
        return emitter;
    }

    public void publish(Long customerId, ChatStreamEvent event) {
        Set<SseEmitter> targets = customerEmitters.get(customerId);
        if (targets != null) {
            for (SseEmitter emitter : targets) {
                sendSafe(emitter, event.type(), event, () -> removeCustomerEmitter(customerId, emitter));
            }
        }
        for (SseEmitter emitter : adminEmitters) {
            sendSafe(emitter, event.type(), event, () -> adminEmitters.remove(emitter));
        }
    }

    @Scheduled(fixedDelay = 25000)
    public void sendHeartbeats() {
        customerEmitters.forEach((customerId, group) -> {
            for (SseEmitter emitter : group) {
                sendPing(emitter, () -> removeCustomerEmitter(customerId, emitter));
            }
        });
        for (SseEmitter emitter : adminEmitters) {
            sendPing(emitter, () -> adminEmitters.remove(emitter));
        }
    }

    @Override
    public void destroy() {
        customerEmitters.values().forEach(group -> group.forEach(this::completeQuietly));
        customerEmitters.clear();
        adminEmitters.forEach(this::completeQuietly);
        adminEmitters.clear();
    }

    private void removeCustomerEmitter(Long customerId, SseEmitter emitter) {
        customerEmitters.computeIfPresent(customerId, (id, group) -> {
            group.remove(emitter);
            return group.isEmpty() ? null : group;
        });
    }

    private void sendSafe(SseEmitter emitter, String eventName, Object payload, Runnable onDead) {
        try {
            emitter.send(SseEmitter.event().name(eventName).data(payload));
        } catch (IOException | IllegalStateException ex) {
            log.debug("Removing closed support chat SSE emitter ({})", ex.getClass().getSimpleName());
            onDead.run();
            completeQuietly(emitter);
        }
    }

    private void sendPing(SseEmitter emitter, Runnable onDead) {
        try {
            emitter.send(SseEmitter.event().comment("keep-alive"));
        } catch (IOException | IllegalStateException ex) {
            onDead.run();
            completeQuietly(emitter);
        }
    }

    private void completeQuietly(SseEmitter emitter) {
        try {
            emitter.complete();
        } catch (RuntimeException ignored) {
            // Connection already closed.
        }
    }
}
