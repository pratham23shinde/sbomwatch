package dev.sbomwatch.common.security;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Counts requests per client in fixed windows. The number of tracked clients is capped: when
 * the table is full and nothing has expired, new clients are refused rather than letting the
 * table grow without bound.
 */
public final class FixedWindowRateLimiter {

    public record Decision(boolean allowed, long retryAfterSeconds) {
    }

    private record Window(long startMillis, int count) {
    }

    static final int MAX_TRACKED_CLIENTS = 10_000;

    private final int limit;
    private final long windowMillis;
    private final LongSupplier clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public FixedWindowRateLimiter(int limit, Duration window, LongSupplier clock) {
        if (limit < 1) {
            throw new IllegalArgumentException("limit must be at least 1");
        }
        this.limit = limit;
        this.windowMillis = window.toMillis();
        this.clock = clock;
    }

    public Decision tryAcquire(String client) {
        long now = clock.getAsLong();
        if (windows.size() >= MAX_TRACKED_CLIENTS && !(windows.containsKey(client))) {
            windows.entrySet().removeIf(e -> now - e.getValue().startMillis() >= windowMillis);
            if (windows.size() >= MAX_TRACKED_CLIENTS) {
                return new Decision(false, retryInSeconds(windowMillis));
            }
        }
        Decision[] result = new Decision[1];
        windows.compute(client, (key, current) -> {
            if (current == null || now - current.startMillis() >= windowMillis) {
                result[0] = new Decision(true, 0);
                return new Window(now, 1);
            }
            if (current.count() < limit) {
                result[0] = new Decision(true, 0);
                return new Window(current.startMillis(), current.count() + 1);
            }
            result[0] = new Decision(false, retryInSeconds(current.startMillis() + windowMillis - now));
            return current;
        });
        return result[0];
    }

    private static long retryInSeconds(long millisLeft) {
        return Math.max(1, (millisLeft + 999) / 1000);
    }
}
