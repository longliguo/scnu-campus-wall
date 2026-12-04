package edu.scnu.campuswall.test;

import edu.scnu.campuswall.cases.community.IContentRemovalCase;
import edu.scnu.campuswall.trigger.http.user.BearerTokenHttpResolver;
import edu.scnu.campuswall.trigger.http.user.ContentRemovalController;
import edu.scnu.campuswall.trigger.http.GlobalHttpExceptionHandler;
import edu.scnu.campuswall.types.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ContentRemovalApiTest {
    @Test
    void deletionUsesAuthenticatedIdentityAndRejectsMissingSession() throws Exception {
        IContentRemovalCase removal = mock(IContentRemovalCase.class);
        BearerTokenHttpResolver session = mock(BearerTokenHttpResolver.class);
        when(session.requireUser(null)).thenThrow(new BusinessException(BusinessException.Kind.UNAUTHENTICATED, "请登录"));
        when(session.requireUser("Bearer test")).thenReturn("actor");
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new ContentRemovalController(removal, session))
                .setControllerAdvice(new GlobalHttpExceptionHandler()).build();
        mvc.perform(delete("/api/v1/me")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/v1/posts/post/comments/comment")).andExpect(status().isUnauthorized());
        verifyNoInteractions(removal);
        mvc.perform(delete("/api/v1/me").header("Authorization", "Bearer test")).andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/posts/post/comments/comment").header("Authorization", "Bearer test"))
                .andExpect(status().isNoContent());
        verify(removal).removeUser("actor");
        verify(removal).removeComment("post", "comment", "actor");
    }
}
