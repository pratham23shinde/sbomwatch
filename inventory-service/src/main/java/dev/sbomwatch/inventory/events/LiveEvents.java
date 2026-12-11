package dev.sbomwatch.inventory.events;

import dev.sbomwatch.common.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The live feed. Events go out only after the database change they describe has committed,
 * so a console never shows an exposure that a rollback then removed. Connections are capped.
 */
@Component
public class LiveEvents {

    static final int MAX_SUBSCRIBERS = 100;
    private static final Duration TIMEOUT = Duration.ofMinutes(30);

    private final Set<SseEmitter> subscribers = ConcurrentHashMap.newKeySet();

    public SseEmitter subscribe() {
        if (subscribers.size() >= MAX_SUBSCRIBERS) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Too many open live feeds, try again later");
        }
        SseEmitter emitter = new SseEmitter(TIMEOUT.toMillis());
        subscribers.add(emitter);
        emitter.onCompletion(() -> subscribers.remove(emitter));
        emitter.onTimeout(() -> subscribers.remove(emitter));
        emitter.onError(error -> subscribers.remove(emitter));
        // A comment now commits the response headers, so the console knows the stream is open
        // without waiting for the first real event or heartbeat.
        try {
            emitter.send(SseEmitter.event().comment("connected"));
        } catch (IOException e) {
            subscribers.remove(emitter);
        }
        return emitter;
    }

    public void publish(String name, Map<String, Object> data) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send(name, data);
                }
            });
        } else {
            send(name, data);
        }
    }

    private void send(String name, Map<String, Object> data) {
        for (SseEmitter emitter : subscribers) {
            try {
                emitter.send(SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON));
            } catch (IOException | IllegalStateException e) {
                subscribers.remove(emitter);
            }
        }
    }

    /** A comment every 25 seconds keeps idle connections open through proxies. */
    @Scheduled(fixedRate = 25_000)
    public void heartbeat() {
        for (SseEmitter emitter : subscribers) {
            try {
                emitter.send(SseEmitter.event().comment("keepalive"));
            } catch (IOException | IllegalStateException e) {
                subscribers.remove(emitter);
            }
        }
    }

    int subscriberCount() {
        return subscribers.size();
    }
}
