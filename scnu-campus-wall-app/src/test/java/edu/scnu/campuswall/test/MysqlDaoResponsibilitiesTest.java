package edu.scnu.campuswall.test;

import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlReportRepository;
import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlFeedbackRepository;
import edu.scnu.campuswall.domain.post.model.entity.ReportCommandEntity;
import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlProfileRepository;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IFeedbackDao;
import edu.scnu.campuswall.infrastructure.dao.IInteractionDao;
import edu.scnu.campuswall.infrastructure.dao.IReportDao;
import edu.scnu.campuswall.infrastructure.dao.IUserSessionDao;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.DataAccessResourceFailureException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MysqlDaoResponsibilitiesTest {
    @Test
    void resolvesUserIdentifierThroughOwningDaoBeforeFeedbackPersistence() {
        IProfileDao profiles = mock(IProfileDao.class);
        IFeedbackDao feedback = mock(IFeedbackDao.class);
        when(profiles.getUserIdByCode("actor")).thenReturn("user-id");
        new MysqlFeedbackRepository(profiles, feedback).insertFeedback("actor", "suggestion");
        verify(profiles).getUserIdByCode("actor");
        verify(feedback).insertFeedback("user-id", "suggestion");
    }

    @Test
    void sessionsUseSeparateDaoAndPreserveTokenHashing() throws Exception {
        IProfileDao ids = mock(IProfileDao.class);
        IMediaDao mediaIds = mock(IMediaDao.class);
        IProfileDao profiles = mock(IProfileDao.class);
        IUserSessionDao sessions = mock(IUserSessionDao.class);
        MysqlProfileRepository repository = new MysqlProfileRepository(mediaIds, profiles, sessions);
        when(profiles.getUserIdByCode("actor")).thenReturn("user-id");
        edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO actor = new edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO();
        actor.setId("user-id");
        actor.setUserCode("actor");
        when(profiles.getProfileByCode("actor", true)).thenReturn(actor);
        when(sessions.getSessionOwnerByTokenHash(any(byte[].class))).thenReturn("actor", (String) null);

        String token = repository.createSession("actor");
        byte[] expectedHash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        ArgumentCaptor<byte[]> savedHash = ArgumentCaptor.forClass(byte[].class);
        verify(sessions).insertSession(eq("user-id"), savedHash.capture());
        verify(profiles).getProfileByCode("actor", true);
        assertArrayEquals(expectedHash, savedHash.getValue());
        assertEquals(Optional.of("actor"), repository.findSessionOwner(token));
        assertTrue(repository.findSessionOwner(token).isEmpty());
        ArgumentCaptor<byte[]> queriedHash = ArgumentCaptor.forClass(byte[].class);
        verify(sessions, times(2)).getSessionOwnerByTokenHash(queriedHash.capture());
        assertArrayEquals(expectedHash, queriedHash.getValue());
        verify(profiles).getUserIdByCode("actor");
    }

    @Test
    void reportsPersistOrderedAttachmentsThroughReportDao() {
        IProfileDao ids = mock(IProfileDao.class);
        IMediaDao mediaIds = mock(IMediaDao.class);
        IReportDao reports = mock(IReportDao.class);
        IInteractionDao interactions = mock(IInteractionDao.class);
        IFeedbackDao feedback = mock(IFeedbackDao.class);
        MysqlReportRepository repository = new MysqlReportRepository(ids, mediaIds, reports);
        when(ids.getUserIdByCode("actor")).thenReturn("user-id");
        when(mediaIds.getReadyMediaIdByCode("first")).thenReturn("first-id");
        when(mediaIds.getReadyMediaIdByCode("second")).thenReturn("second-id");

        assertTrue(repository.insert(new ReportCommandEntity("post", "actor", "spam", "reason", List.of("first", "second"))));
        ArgumentCaptor<String> reportId = ArgumentCaptor.forClass(String.class);
        verify(reports).insertReport(reportId.capture(), eq("post"), eq("user-id"), eq("spam"), eq("reason"));
        verify(reports).insertReportMedia(reportId.getValue(), 1, "first-id");
        verify(reports).insertReportMedia(reportId.getValue(), 2, "second-id");
        verifyNoMoreInteractions(reports);
        verifyNoInteractions(interactions, feedback);
    }

    @Test
    void duplicateReportsDoNotInsertAttachments() {
        IProfileDao ids = mock(IProfileDao.class);
        IMediaDao mediaIds = mock(IMediaDao.class);
        IReportDao reports = mock(IReportDao.class);
        MysqlReportRepository repository = new MysqlReportRepository(ids, mediaIds, reports);
        when(ids.getUserIdByCode("actor")).thenReturn("user-id");
        when(reports.insertReport(anyString(), eq("post"), eq("user-id"), eq("spam"), eq("reason")))
                .thenThrow(new DuplicateKeyException("举报已存在"));

        assertFalse(repository.insert(new ReportCommandEntity("post", "actor", "spam", "reason", List.of("image"))));
        verify(reports, never()).insertReportMedia(anyString(), anyInt(), anyString());
        verify(mediaIds, never()).getReadyMediaIdByCode(anyString());
        DataAccessResourceFailureException failure = new DataAccessResourceFailureException("数据库不可用");
        when(reports.insertReport(anyString(), eq("post"), eq("user-id"), eq("spam"), eq("reason")))
                .thenThrow(failure);
        assertSame(failure, assertThrows(DataAccessResourceFailureException.class,
                () -> repository.insert(new ReportCommandEntity("post", "actor", "spam", "reason", List.of("image")))));
    }

    @Test
    void feedbackUsesOnlyFeedbackDao() {
        IProfileDao ids = mock(IProfileDao.class);
        IMediaDao mediaIds = mock(IMediaDao.class);
        IInteractionDao interactions = mock(IInteractionDao.class);
        IReportDao reports = mock(IReportDao.class);
        IFeedbackDao feedback = mock(IFeedbackDao.class);
        MysqlFeedbackRepository repository = new MysqlFeedbackRepository(ids, feedback);
        when(ids.getUserIdByCode("actor")).thenReturn("user-id");

        repository.insertFeedback("actor", "suggestion");
        verify(feedback).insertFeedback("user-id", "suggestion");
        verifyNoMoreInteractions(feedback);
        verifyNoInteractions(interactions, reports);
    }
}
