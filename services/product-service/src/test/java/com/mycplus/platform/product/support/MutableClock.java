package com.mycplus.platform.product.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A controllable UTC clock for service and integration tests. It never advances on its own.
 */
public final class MutableClock extends Clock {

    public static final Instant T0 = Instant.parse("2026-01-15T09:30:00Z");
    public static final Instant T1 = Instant.parse("2026-01-15T10:45:00Z");
    public static final Instant T2 = Instant.parse("2026-01-15T12:00:00Z");

    private final AtomicReference<Instant> current;

    public MutableClock(Instant initial) {
        this.current = new AtomicReference<>(
                Objects.requireNonNull(initial, "initial instant must not be null"));
    }

    public void set(Instant instant) {
        current.set(Objects.requireNonNull(instant, "instant must not be null"));
    }

    public void advance(Duration duration) {
        Objects.requireNonNull(duration, "duration must not be null");
        current.updateAndGet(instant -> instant.plus(duration));
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        Objects.requireNonNull(zone, "zone must not be null");
        if (ZoneOffset.UTC.equals(zone)) {
            return this;
        }
        return Clock.fixed(current.get(), zone);
    }

    @Override
    public Instant instant() {
        return current.get();
    }
}
