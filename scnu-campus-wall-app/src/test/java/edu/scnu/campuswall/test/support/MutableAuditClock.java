package edu.scnu.campuswall.test.support;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** 显式推进业务时间，避免流程测试通过真实等待绕过频率规则。 */
public class MutableAuditClock extends Clock {
    private Instant now = Instant.now();
    public void advanceSeconds(long seconds) { now = now.plusSeconds(seconds); }
    @Override public Instant instant() { return now; }
    @Override public ZoneId getZone() { return ZoneOffset.UTC; }
    @Override public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
}
