package dev.sbomwatch.common.security;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class FixedWindowRateLimiterTest {

    @Test
    void allowsTheLimitThenRefusesUntilTheWindowPasses() {
        AtomicLong now = new AtomicLong(0);
        var limiter = new FixedWindowRateLimiter(2, Duration.ofSeconds(60), now::get);

        assertThat(limiter.tryAcquire("a").allowed()).isTrue();
        assertThat(limiter.tryAcquire("a").allowed()).isTrue();
        var refused = limiter.tryAcquire("a");
        assertThat(refused.allowed()).isFalse();
        assertThat(refused.retryAfterSeconds()).isEqualTo(60);

        now.set(60_000);
        assertThat(limiter.tryAcquire("a").allowed()).isTrue();
    }

    @Test
    void clientsAreCountedSeparately() {
        var limiter = new FixedWindowRateLimiter(1, Duration.ofSeconds(60), () -> 0L);
        assertThat(limiter.tryAcquire("a").allowed()).isTrue();
        assertThat(limiter.tryAcquire("b").allowed()).isTrue();
        assertThat(limiter.tryAcquire("a").allowed()).isFalse();
    }

    @Test
    void refusesNewClientsWhenTheTableIsFullAndNothingExpired() {
        var limiter = new FixedWindowRateLimiter(5, Duration.ofSeconds(60), () -> 0L);
        for (int i = 0; i < FixedWindowRateLimiter.MAX_TRACKED_CLIENTS; i++) {
            limiter.tryAcquire("client-" + i);
        }
        assertThat(limiter.tryAcquire("one-more").allowed()).isFalse();
        assertThat(limiter.tryAcquire("client-0").allowed()).isTrue();
    }

    @Test
    void rejectsNonPositiveLimits() {
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> new FixedWindowRateLimiter(0, Duration.ofSeconds(1), () -> 0L))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
