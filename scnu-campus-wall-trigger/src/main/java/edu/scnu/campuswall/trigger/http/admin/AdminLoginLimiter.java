package edu.scnu.campuswall.trigger.http.admin;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/** 单实例认证入口限流；有界存储，连续五次失败后冷却十五分钟。 */
public class AdminLoginLimiter {
    private record Attempts(int count, Instant expiresAt) {}
    private final Map<String, Attempts> failures = new LinkedHashMap<>();
    private final Clock clock;
    public AdminLoginLimiter(Clock clock) { this.clock = clock; }
    public synchronized boolean blocked(String source, Instant now) {
        Attempts attempts = failures.get(source);
        if (attempts == null) return false;
        if (!now.isBefore(attempts.expiresAt())) {
            failures.remove(source);
            return false;
        }
        return attempts.count() >= 5;
    }
    public synchronized void failed(String source) {
        Instant now = clock.instant();
        blocked(source, now);
        Attempts previous = failures.get(source);
        if (previous == null && failures.size() >= 10000) failures.remove(failures.keySet().iterator().next());
        failures.put(source, previous == null ? new Attempts(1, now.plusSeconds(900))
                : new Attempts(previous.count() + 1, previous.count() == 4 ? now.plusSeconds(900) : previous.expiresAt()));
    }
    public synchronized void succeeded(String source) { failures.remove(source); }
}
