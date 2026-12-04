package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditDecisionEnumVO;
import edu.scnu.campuswall.domain.post.model.entity.MediaEntity;
import edu.scnu.campuswall.domain.post.service.IMediaService;
import edu.scnu.campuswall.infrastructure.adapter.port.QwenSemanticAuditPort;
import edu.scnu.campuswall.infrastructure.adapter.port.AliyunContentSafetyPort;
import edu.scnu.campuswall.infrastructure.gateway.QwenAuditClient;
import edu.scnu.campuswall.infrastructure.aliyun.AliyunContentSafetyClient;
import java.time.Instant;
import java.util.List;
import edu.scnu.campuswall.infrastructure.aliyun.dto.AliyunModerationResultDTO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuditPortTest {
    @Test
    void safetyChecksAllImagesAndDoesNotTreatPassAsApproval() {
        AliyunContentSafetyClient client = mock(AliyunContentSafetyClient.class);
        IMediaService media = mock(IMediaService.class);
        byte[] first = new byte[16];
        byte[] second = new byte[17];
        when(client.checkText("POST", "text")).thenReturn(new AliyunModerationResultDTO("Pass", List.of()));
        when(media.get("first")).thenReturn(new MediaEntity("first", "user", "image/png", first));
        when(media.get("second")).thenReturn(new MediaEntity("second", "user", "image/png", second));
        when(client.checkImage(first)).thenReturn(new AliyunModerationResultDTO("Pass", List.of()));
        when(client.checkImage(second)).thenReturn(new AliyunModerationResultDTO("Block", List.of()));
        AliyunContentSafetyPort port = new AliyunContentSafetyPort(client, media);
        assertEquals(AuditDecisionEnumVO.REJECTED, port.check(audit("[\"first\",\"second\"]")).decision());
        verify(media).requireOwner("first", "user");
        verify(media).requireOwner("second", "user");
        verify(client).checkImage(first);
        verify(client).checkImage(second);
        when(client.checkImage(second)).thenReturn(new AliyunModerationResultDTO("Pass", List.of()));
        assertEquals(AuditDecisionEnumVO.CONTINUE, port.check(audit("[\"first\",\"second\"]")).decision());
    }

    @Test
    void unavailableTextStopsImageCallsAndBecomesManualReview() {
        AliyunContentSafetyClient client = mock(AliyunContentSafetyClient.class);
        IMediaService media = mock(IMediaService.class);
        when(client.checkText("POST", "text")).thenReturn(new AliyunModerationResultDTO("UNAVAILABLE", List.of()));
        assertEquals(AuditDecisionEnumVO.REVIEW, new AliyunContentSafetyPort(client, media)
                .check(audit("[\"first\"]")).decision());
        verifyNoInteractions(media);
    }

    @Test
    void semanticFailureIsManualAndPassOnlyContinues() {
        QwenAuditClient client = mock(QwenAuditClient.class);
        QwenSemanticAuditPort port = new QwenSemanticAuditPort(client);
        when(client.check("POST", "text")).thenReturn("UNAVAILABLE");
        assertEquals(AuditDecisionEnumVO.REVIEW, port.check(audit("[]")).decision());
        when(client.check("POST", "text")).thenReturn("PASS");
        assertEquals(AuditDecisionEnumVO.CONTINUE, port.check(audit("[]")).decision());
    }

    @Test
    void uncertainSemanticResultContinuesButExplicitBlockStillRejects() {
        QwenAuditClient client = mock(QwenAuditClient.class);
        QwenSemanticAuditPort port = new QwenSemanticAuditPort(client);
        when(client.check("POST", "text")).thenReturn("REVIEW");
        assertEquals(AuditDecisionEnumVO.CONTINUE, port.check(audit("[]")).decision());
        when(client.check("POST", "text")).thenReturn("BLOCK");
        assertEquals(AuditDecisionEnumVO.REJECTED, port.check(audit("[]")).decision());
    }

    private static AuditEntity audit(String images) {
        return new AuditEntity("audit", "POST", "user", "text", images, "[]", "PROCESSING", "", "post", 1,
                "hash", Instant.EPOCH, Instant.EPOCH);
    }
}
