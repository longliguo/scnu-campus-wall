package edu.scnu.campuswall.trigger.http;

import edu.scnu.campuswall.api.dto.PageResponseDTO;
import edu.scnu.campuswall.api.dto.PostDTO;
import edu.scnu.campuswall.domain.community.model.PageVO;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.domain.post.service.InteractionService;
import edu.scnu.campuswall.domain.profile.service.ProfileService;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import java.util.Map;

@Component
@Profile({"local", "test-memory"})
public class PostResponseMapper {
    private final ProfileService profiles;
    private final InteractionService interactions;

    public PostResponseMapper(ProfileService profiles, InteractionService interactions) {
        this.profiles = profiles;
        this.interactions = interactions;
    }

    PageResponseDTO<PostDTO> page(PageVO<PostAggregate> source, String viewer) {
        Map<String, InteractionVO> reactions =
                interactions.statuses(source.items().stream().map(PostAggregate::id).toList(), viewer);
        return new PageResponseDTO<>(source.items().stream()
                .map(post -> dto(post, viewer, false, reactions.getOrDefault(post.id(), new InteractionVO(0, 0, false, false))))
                .toList(),
                source.hasMore(), source.nextCursor());
    }

    PostDTO dto(PostAggregate post, String viewer, boolean detail) {
        return dto(post, viewer, detail, interactions.status(post.id(), viewer));
    }

    private PostDTO dto(PostAggregate post, String viewer, boolean detail, InteractionVO reaction) {
        ProfileEntity author = "campus".equals(post.authorId()) ? null : profiles.get(post.authorId());
        return new PostDTO(post.id(), post.authorId(), author == null ? "校园墙" : author.nickname(),
                author == null ? "" : author.avatar(), post.category().code(), post.category().label(), post.content(),
                post.images(), post.contactType(), detail && viewer != null ? post.contactAccount() : "",
                post.pinned(), post.createdAt(), post.views(), reaction.likes(), reaction.comments(),
                reaction.liked(), reaction.favorited(), author != null && "verified".equals(author.verification()));
    }
}
