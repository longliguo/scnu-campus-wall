package edu.scnu.campuswall.infrastructure.config;

import edu.scnu.campuswall.domain.audit.service.impl.AuditServiceImpl;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration
@EnableScheduling
public class AuditRuleRefreshConfig {
    private final AuditServiceImpl audits;
    public AuditRuleRefreshConfig(AuditServiceImpl audits) { this.audits = audits; }

    @Scheduled(cron = "0 0 4 * * *", zone = "Asia/Shanghai")
    public void refreshRules() { audits.refreshRules(); }
}
