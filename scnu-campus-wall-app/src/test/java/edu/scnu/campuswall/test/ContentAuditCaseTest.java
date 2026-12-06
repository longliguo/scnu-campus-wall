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
    void manualDecisionReasonsHaveTwoHundredCharacterLimit() {
        for (boolean approved : java.util.List.of(true, false)) {
            for (int length : java.util.List.of(200, 201)) {
                edu.scnu.campuswall.test.support.MutableAuditClock clock = new edu.scnu.campuswall.test.support.MutableAuditClock();
                edu.scnu.campuswall.test.support.MemoryAuditRepository rows =
                        new edu.scnu.campuswall.test.support.MemoryAuditRepository((String id) -> false);
                IAuditService audits = TestAuditServices.create(rows,
                        new edu.scnu.campuswall.test.support.MemoryAuditPolicyRepository(), clock);
                rows.insert(new AuditEntity("draft", "POST", "author", "正文", "[]", "[]", "PENDING", "",
                        "post", 3, "hash", clock.instant(), clock.instant()));
                ContentAuditCaseImpl service = new ContentAuditCaseImpl(audits, mock(IPostService.class), mock(ICategoryService.class),
                        mock(IProfileService.class), mock(IProfileRemovalService.class), mock(IMediaService.class), mock(IInteractionCase.class),
                        mock(IInteractionService.class), mock(IAdminAccountService.class));
                String reason = "字".repeat(length);
                if (length == 200) {
                    service.review("admin", "draft", approved, reason);
                    assertEquals(approved ? "APPROVED" : "REJECTED", rows.lockById("draft").status());
                } else {
                    assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                            () -> service.review("admin", "draft", approved, reason));
                    assertEquals("PENDING", rows.lockById("draft").status());
                }
            }
        }
    }

    @Test
    void olderProfileCannotOverwriteNewerApprovedProfile() {
        edu.scnu.campuswall.test.support.MutableAuditClock clock = new edu.scnu.campuswall.test.support.MutableAuditClock();
        edu.scnu.campuswall.test.support.MemoryAuditRepository rows =
                new edu.scnu.campuswall.test.support.MemoryAuditRepository((String id) -> false);
        IAuditService audits = TestAuditServices.create(rows,
                new edu.scnu.campuswall.test.support.MemoryAuditPolicyRepository(), clock);
        java.time.Instant now = clock.instant();
        rows.insert(new AuditEntity("older", "PROFILE", "author", "旧昵称", "[]", "[]", "PENDING", "",
                null, 3, "old", now, now));
        rows.insert(new AuditEntity("newer", "PROFILE", "author", "新昵称", "[]", "[]", "APPROVED", "",
                "author", 3, "new", now.plusSeconds(1), now.plusSeconds(2)));
        IProfileService profiles = mock(IProfileService.class);
        ProfileEntity current = new ProfileEntity("author", "新昵称", "", "unverified", "student");
        when(profiles.lock("author")).thenReturn(current);
        when(profiles.update(anyString(), anyString(), anyString())).thenReturn(current);
        ContentAuditCaseImpl service = new ContentAuditCaseImpl(audits, mock(IPostService.class), mock(ICategoryService.class),
                profiles, mock(IProfileRemovalService.class), mock(IMediaService.class), mock(IInteractionCase.class),
                mock(IInteractionService.class), mock(IAdminAccountService.class));
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> service.review("admin", "older", true, ""));
        verify(profiles, never()).update(anyString(), anyString(), anyString());
        assertEquals("PENDING", rows.lockById("older").status());
    }

    @Test
    void legacyPostSubmittedBeforeBanCanStillBeApproved() {
        IAuditService audits = mock(IAuditService.class);
        IProfileService profiles = mock(IProfileService.class);
        IPostService posts = mock(IPostService.class);
        java.time.Instant now = java.time.Instant.now();
        AuditEntity draft = new AuditEntity("legacy", "POST", "author", "已提交正文", "[]",
                "[\"life\",\"\",\"\",\"\",\"\"]", "PENDING", "", null, 3, "hash", now, now);
        when(audits.lock("legacy")).thenReturn(draft);
        when(profiles.lock("author")).thenReturn(new ProfileEntity("author", "作者", "", "unverified", "student", true));
        edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate post =
                mock(edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate.class);
        when(post.id()).thenReturn("published");
        when(posts.publish("author", "life", "已提交正文", java.util.List.of(), "", "")).thenReturn(post);
        ContentAuditCaseImpl service = new ContentAuditCaseImpl(audits, posts, mock(ICategoryService.class),
                profiles, mock(IProfileRemovalService.class), mock(IMediaService.class), mock(IInteractionCase.class),
                mock(IInteractionService.class), mock(IAdminAccountService.class));
        service.review("admin", "legacy", true, "");
        verify(audits).recordDecision("legacy", "APPROVED", "", "published");
        verify(audits).rememberDecision(draft, "APPROVED", "");
    }

    @Test
    void bannedAuthorsCommentsAndProfilesStillCannotBeApproved() {
        for (String scene : java.util.List.of("COMMENT", "PROFILE")) {
            IAuditService audits = mock(IAuditService.class);
            IProfileService profiles = mock(IProfileService.class);
            java.time.Instant now = java.time.Instant.now();
            when(audits.lock("draft")).thenReturn(new AuditEntity("draft", scene, "author", "正文", "[]",
                    "[]", "PENDING", "", null, 3, "hash", now, now));
            when(profiles.get("author")).thenReturn(new ProfileEntity("author", "旧快照", "", "unverified", "student", false));
            when(profiles.lock("author")).thenReturn(new ProfileEntity("author", "作者", "", "unverified", "student", true));
            ContentAuditCaseImpl service = new ContentAuditCaseImpl(audits, mock(IPostService.class), mock(ICategoryService.class),
                    profiles, mock(IProfileRemovalService.class), mock(IMediaService.class), mock(IInteractionCase.class),
                    mock(IInteractionService.class), mock(IAdminAccountService.class));
            edu.scnu.campuswall.types.exception.BusinessException failure = assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                    () -> service.review("admin", "draft", true, ""));
            assertEquals(edu.scnu.campuswall.types.exception.BusinessException.Kind.FORBIDDEN, failure.kind());
            verify(audits, never()).recordDecision(anyString(), anyString(), anyString(), any());
        }
    }

    @Test
    void pendingProfileDoesNotChangePublicProfile() {
        IAuditService audits = mock(IAuditService.class);
        IProfileService profiles = mock(IProfileService.class);
        when(profiles.lock("student-a")).thenReturn(new ProfileEntity("student-a", "旧昵称", "", "unverified", "student"));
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
