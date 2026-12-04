package edu.scnu.campuswall.test;

import edu.scnu.campuswall.cases.audit.impl.ContentAuditCaseImpl;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.service.IAuditService;
import edu.scnu.campuswall.domain.admin.service.IAdminAccountService;
import edu.scnu.campuswall.domain.post.service.*;
import edu.scnu.campuswall.domain.profile.service.*;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import edu.scnu.campuswall.cases.community.IInteractionCase;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class ContentAuditCaseTest {
    @Test
    void pendingProfileDoesNotChangePublicProfile() {
        IAuditService audits = mock(IAuditService.class);
        IProfileService profiles = mock(IProfileService.class);
        when(profiles.get("student-a")).thenReturn(new ProfileEntity("student-a", "旧昵称", "", "unverified", "student"));
        when(audits.submitDraft(anyString(), anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(new AuditEntity("audit-1", "PROFILE", "student-a", "新昵称", "[]", "[]", "PENDING", "", null, 1, "hash", java.time.Instant.now(), java.time.Instant.now()));
        ContentAuditCaseImpl service = new ContentAuditCaseImpl(audits, mock(IPostService.class), mock(ICategoryService.class),
                profiles, mock(IProfileRemovalService.class), mock(IMediaService.class), mock(IInteractionCase.class),
                mock(IInteractionService.class), mock(IAdminAccountService.class));
        AuditEntity result = service.submit("student-a", "PROFILE", "新昵称", java.util.List.of(), "", "", "", "", "");
        assertEquals("PENDING", result.status());
        verify(profiles, never()).update(anyString(), anyString(), anyString());
    }
}
