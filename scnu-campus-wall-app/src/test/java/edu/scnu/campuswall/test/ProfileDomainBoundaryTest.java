package edu.scnu.campuswall.test;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRepository;
import edu.scnu.campuswall.domain.profile.service.IProfileService;
import edu.scnu.campuswall.domain.profile.service.impl.ProfileServiceImpl;
import org.junit.jupiter.api.Test;
import edu.scnu.campuswall.domain.post.service.IMediaService;
import static org.mockito.Mockito.doThrow;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ProfileDomainBoundaryTest {
    @Test
    void rejectsUnownedAvatarEvenWhenCalledWithoutHttpController() {
        IProfileRepository repository = mock(IProfileRepository.class);
        IMediaService media = mock(IMediaService.class);
        doThrow(BusinessException.invalid("请使用自己上传的图片")).when(media)
                .requireOwner("11111111-1111-1111-1111-111111111111", "student-a");
        IProfileService service = new ProfileServiceImpl(repository, media);
        assertThrows(BusinessException.class, () -> service.update("student-a", null,
                "11111111-1111-1111-1111-111111111111"));
        verify(repository, never()).update(eq("student-a"), any());
    }
}
