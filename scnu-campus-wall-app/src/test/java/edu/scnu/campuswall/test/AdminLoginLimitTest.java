package edu.scnu.campuswall.test;

import edu.scnu.campuswall.trigger.http.admin.AdminLoginLimiter;
import org.junit.jupiter.api.Test;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import static org.junit.jupiter.api.Assertions.*;

class AdminLoginLimitTest {
    @Test
    void cooldownStartsAtFifthFailureInsteadOfFirstFailure() {
        TestClock clock = new TestClock();
        AdminLoginLimiter limiter = new AdminLoginLimiter(clock);
        for (int attempt = 0; attempt < 4; attempt++) limiter.failed("source");
        clock.now = Instant.EPOCH.plusSeconds(800);
        limiter.failed("source");
        assertTrue(limiter.blocked("source", Instant.EPOCH.plusSeconds(1699)));
        assertFalse(limiter.blocked("source", Instant.EPOCH.plusSeconds(1700)));
    }
    private static final class TestClock extends Clock {
        private Instant now = Instant.EPOCH;
        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
    @Test
    void failuresExpireAndSuccessResetsOnlyItsOwnSource() {
        AdminLoginLimiter limiter = new AdminLoginLimiter(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        for (int attempt = 0; attempt < 5; attempt++) limiter.failed("source");
        assertTrue(limiter.blocked("source", Instant.EPOCH.plusSeconds(899)));
        assertFalse(limiter.blocked("other", Instant.EPOCH));
        assertFalse(limiter.blocked("source", Instant.EPOCH.plusSeconds(900)));
        limiter.succeeded("source");
        assertFalse(limiter.blocked("source", Instant.EPOCH));
    }
    @Test
    void successfulLoginResetsFailures() {
        AdminLoginLimiter limiter = new AdminLoginLimiter(Clock.systemUTC());
        for (int attempt = 0; attempt < 5; attempt++) limiter.failed("source");
        limiter.succeeded("source");
        assertFalse(limiter.blocked("source", Instant.now()));
    }
}
