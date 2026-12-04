package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.audit.model.valobj.AuditDecisionEnumVO;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO;
import edu.scnu.campuswall.domain.audit.service.TextAuditChain;
import edu.scnu.campuswall.domain.audit.service.ITextAuditRule;
import edu.scnu.campuswall.domain.audit.model.valobj.TextAuditContextVO;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TextAuditChainTest {
    @Test
    void sourcesDistinguishTemplatesHistoryAndRemoteRules() {
        ITextAuditRule template = new edu.scnu.campuswall.domain.audit.service.ConfiguredTextAuditRule(List.of(new edu.scnu.campuswall.domain.audit.model.valobj.AuditRuleVO(List.of("ad"), "REJECT", "ADVERTISING_TEMPLATE")));
        assertEquals("ADVERTISING_TEMPLATE", new TextAuditChain(List.of(template)).check("POST", "ad", "1").source());
        ITextAuditRule history = new edu.scnu.campuswall.domain.audit.service.HistoryTextAuditRule((TextAuditContextVO context) -> java.util.Optional.of(new AuditResultVO(AuditDecisionEnumVO.REJECTED, "history")));
        assertEquals("HISTORY", new TextAuditChain(List.of(history)).check("POST", "text", "1").source());
        ITextAuditRule semantic = new edu.scnu.campuswall.domain.audit.service.SemanticTextAuditRule((edu.scnu.campuswall.domain.audit.model.entity.AuditEntity audit) -> new AuditResultVO(AuditDecisionEnumVO.REJECTED, "semantic"));
        assertEquals("BAILIAN", new TextAuditChain(List.of(semantic)).check("POST", "text", "1").source());
        ITextAuditRule safety = new edu.scnu.campuswall.domain.audit.service.ContentSafetyTextAuditRule((edu.scnu.campuswall.domain.audit.model.entity.AuditEntity audit) -> new AuditResultVO(AuditDecisionEnumVO.REVIEW, "safety"));
        assertEquals("ALIYUN", new TextAuditChain(List.of(safety)).check("POST", "text", "1").source());
        assertNull(new TextAuditChain(List.of()).check("POST", "text", "1").source());
    }

    @Test
    void exposesSourceOfRejectingRule() {
        ITextAuditRule phrase = new edu.scnu.campuswall.domain.audit.service.ConfiguredTextAuditRule(List.of(new edu.scnu.campuswall.domain.audit.model.valobj.AuditRuleVO(List.of("blocked"), "REJECT")));
        AuditResultVO result = new TextAuditChain(List.of(phrase)).check("POST", "blocked", "1");
        assertEquals("PROHIBITED_PHRASE", result.source());
    }

    @Test
    void phraseRejectsOnlyMatchAndTemplateRequiresAllParts() {
        ITextAuditRule phrase = new edu.scnu.campuswall.domain.audit.service.ConfiguredTextAuditRule(List.of(new edu.scnu.campuswall.domain.audit.model.valobj.AuditRuleVO(List.of("禁止样例"), "REJECT")));
        ITextAuditRule ad = new edu.scnu.campuswall.domain.audit.service.ConfiguredTextAuditRule(List.of(new edu.scnu.campuswall.domain.audit.model.valobj.AuditRuleVO(List.of("推广样例", "联系样例"), "REJECT")));
        TextAuditChain chain = new TextAuditChain(List.of(phrase, ad));
        assertEquals(AuditDecisionEnumVO.REJECTED, chain.check("POST", "禁止样例", "1").decision());
        assertEquals(AuditDecisionEnumVO.CONTINUE, chain.check("POST", "联系样例", "1").decision());
        assertEquals(AuditDecisionEnumVO.REJECTED, chain.check("POST", "推广样例，联系样例", "1").decision());
    }

    @Test
    void historyMissContinuesAndHitReturnsStoredDecision() {
        ITextAuditRule miss = new edu.scnu.campuswall.domain.audit.service.HistoryTextAuditRule(
                (TextAuditContextVO text) -> java.util.Optional.empty());
        assertEquals(AuditDecisionEnumVO.CONTINUE, new TextAuditChain(List.of(miss)).check("POST", "正文", "1").decision());
        ITextAuditRule hit = new edu.scnu.campuswall.domain.audit.service.HistoryTextAuditRule(
                (TextAuditContextVO text) -> java.util.Optional.of(new AuditResultVO(AuditDecisionEnumVO.APPROVED, "")));
        assertEquals(AuditDecisionEnumVO.APPROVED, new TextAuditChain(List.of(hit)).check("POST", "正文", "1").decision());
    }
    @Test
    void noRuleOrNoMatchMustNotApprove() {
        assertEquals(AuditDecisionEnumVO.CONTINUE, new TextAuditChain(List.of()).check("POST", "正文", "1").decision());
    }

    @Test
    void rejectionStopsLaterRules() {
        AtomicInteger laterCalls = new AtomicInteger();
        ITextAuditRule reject = (TextAuditContextVO text) -> new AuditResultVO(AuditDecisionEnumVO.REJECTED, "违规");
        ITextAuditRule later = (TextAuditContextVO text) -> {
            laterCalls.incrementAndGet();
            return AuditResultVO.next();
        };
        assertEquals(AuditDecisionEnumVO.REJECTED, new TextAuditChain(List.of(reject, later)).check("POST", "正文", "1").decision());
        assertEquals(0, laterCalls.get());
    }

    @Test
    void normalizationKeepsOriginalForHistoryMatching() {
        ITextAuditRule inspect = (TextAuditContextVO text) -> {
            assertEquals("ＡBC", text.original());
            assertEquals("abc", text.normalized());
            assertEquals("POST", text.scene());
            assertEquals("1", text.ruleVersion());
            return new AuditResultVO(AuditDecisionEnumVO.APPROVED, "历史通过");
        };
        assertEquals(AuditDecisionEnumVO.APPROVED, new TextAuditChain(List.of(inspect)).check("POST", "ＡBC", "1").decision());
    }
}
