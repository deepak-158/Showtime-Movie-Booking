package com.showtime.show;

import com.showtime.show.SeatsChangedEvent.SeatChange;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Keeps one Server-Sent-Events stream per open seat map and pushes seat changes to it.
 * In-memory, so it works for a single instance. With several instances, relay SeatsChangedEvent
 * through Redis pub/sub or a message broker and let each instance feed its own emitters.
 */
@Slf4j
@Component
public class SeatEventBroadcaster {

    public record SeatUpdate(List<SeatChange> changes, boolean refresh) {}

    private static final long TIMEOUT_MS = 30 * 60 * 1000L;   // browsers reconnect on their own

    private final Map<Long, Set<SseEmitter>> emittersByShow = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long showId) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        emittersByShow.computeIfAbsent(showId, k -> new CopyOnWriteArraySet<>()).add(emitter);
        Runnable cleanup = () -> remove(showId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(t -> cleanup.run());
        try {
            emitter.send(SseEmitter.event().name("ready").data("ok"));
        } catch (IOException e) {
            cleanup.run();
        }
        return emitter;
    }

    public void publish(Long showId, SeatUpdate update) {
        Set<SseEmitter> emitters = emittersByShow.get(showId);
        if (emitters == null) {
            return;
        }
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("seats").data(update, MediaType.APPLICATION_JSON));
            } catch (IOException | IllegalStateException e) {
                remove(showId, emitter);
            }
        }
    }

    /** Keeps proxies from closing idle streams and lets us notice clients that went away. */
    @Scheduled(fixedRate = 25_000)
    public void heartbeat() {
        emittersByShow.forEach((showId, emitters) -> {
            for (SseEmitter emitter : emitters) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));
                } catch (IOException | IllegalStateException e) {
                    remove(showId, emitter);
                }
            }
        });
    }

    private void remove(Long showId, SseEmitter emitter) {
        Set<SseEmitter> set = emittersByShow.get(showId);
        if (set != null) {
            set.remove(emitter);
            if (set.isEmpty()) {
                emittersByShow.remove(showId, set);
            }
        }
    }
}
