package edu.scnu.campuswall.test;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.domain.post.adapter.repository.IFeedbackRepository;
import edu.scnu.campuswall.domain.post.adapter.repository.IReportRepository;
import edu.scnu.campuswall.domain.post.model.entity.ReportCommandEntity;
import edu.scnu.campuswall.domain.post.service.IMediaService;
import edu.scnu.campuswall.domain.post.service.impl.FeedbackServiceImpl;
import edu.scnu.campuswall.domain.post.service.impl.ReportServiceImpl;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReportFeedbackServiceTest {
    @Test
    void normalizesReportAndChecksMediaBeforeSaving() {
        IReportRepository repository = mock(IReportRepository.class);
        IMediaService media = mock(IMediaService.class);
        ReportServiceImpl service = new ReportServiceImpl(repository, media);
        when(repository.insert(any(ReportCommandEntity.class))).thenReturn(true);
        assertTrue(service.report("post", "actor", " 类型 ", " 原因 ", List.of("media")));
        verify(media).requireOwner("media", "actor");
        verify(repository).insert(new ReportCommandEntity("post", "actor", "类型", "原因", List.of("media")));
    }

    @Test
    void rejectsForeignMediaWithoutSavingReport() {
        IReportRepository repository = mock(IReportRepository.class);
        IMediaService media = mock(IMediaService.class);
        ReportServiceImpl service = new ReportServiceImpl(repository, media);
        doThrow(BusinessException.invalid("请使用自己上传的图片")).when(media).requireOwner("foreign", "actor");
        assertThrows(BusinessException.class,
                () -> service.report("post", "actor", null, "原因", List.of("foreign")));
        verifyNoInteractions(repository);
    }

    @Test
    void preservesReportLengthImageLimitsAndDefaultType() {
        IReportRepository repository = mock(IReportRepository.class);
        IMediaService media = mock(IMediaService.class);
        ReportServiceImpl service = new ReportServiceImpl(repository, media);
        assertThrows(BusinessException.class, () -> service.report("post", "actor", "x".repeat(31), "原因", List.of()));
        assertThrows(BusinessException.class, () -> service.report("post", "actor", null, " ", List.of()));
        assertThrows(BusinessException.class, () -> service.report("post", "actor", null, "x".repeat(201), List.of()));
        assertThrows(BusinessException.class, () -> service.report("post", "actor", null, "原因", List.of("a", "b", "c", "d")));
        verifyNoInteractions(repository, media);
        service.report("post", "actor", null, "x".repeat(200), null);
        verify(repository).insert(new ReportCommandEntity("post", "actor", "其他原因", "x".repeat(200), List.of()));
    }

    @Test
    void feedbackTrimsAndEnforcesOneToThousandCharacters() {
        IFeedbackRepository repository = mock(IFeedbackRepository.class);
        FeedbackServiceImpl service = new FeedbackServiceImpl(repository);
        assertThrows(BusinessException.class, () -> service.feedback("actor", null));
        assertThrows(BusinessException.class, () -> service.feedback("actor", " "));
        assertThrows(BusinessException.class, () -> service.feedback("actor", "x".repeat(1001)));
        verifyNoInteractions(repository);
        service.feedback("actor", " 内容 ");
        service.feedback("actor", "x".repeat(1000));
        verify(repository).insertFeedback("actor", "内容");
        verify(repository).insertFeedback("actor", "x".repeat(1000));
    }
}
