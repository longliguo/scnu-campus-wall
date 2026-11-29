package edu.scnu.campuswall.cases.community.impl;

import edu.scnu.campuswall.cases.community.IPostViewCase;
import edu.scnu.campuswall.cases.community.model.PostView;
import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.domain.post.service.IInteractionService;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import edu.scnu.campuswall.domain.profile.service.IProfileService;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Map;

@Service
public class PostViewCaseImpl implements IPostViewCase {
    private final IProfileService profiles;
    private final IInteractionService interactions;

    public PostViewCaseImpl(IProfileService profiles, IInteractionService interactions) {
        this.profiles = profiles;
        this.interactions = interactions;
    }

    @Override
    public PageVO<PostView> page(PageVO<PostAggregate> source, String viewer) {
        if (source.items().isEmpty()) return new PageVO<>(List.of(), source.hasMore(), source.nextCursor());
        List<String> authorIds = source.items().stream().map(PostAggregate::authorId)
                .filter((String id) -> !"campus".equals(id)).distinct().toList();
        Map<String, ProfileEntity> authors = profiles.getMany(authorIds);
        Map<String, InteractionVO> reactions = interactions.statuses(
                source.items().stream().map(PostAggregate::id).toList(), viewer);
        List<PostView> views = source.items().stream().map((PostAggregate post) -> {
            ProfileEntity author = authors.get(post.authorId());
            if (author == null && !"campus".equals(post.authorId())) {
                throw BusinessException.missing("作者资料不存在");
            }
            return new PostView(post, author, reactions.getOrDefault(post.id(), new InteractionVO(0, 0, false, false)), post.visibleContactAccount(viewer, false));
        }).toList();
        return new PageVO<>(views, source.hasMore(), source.nextCursor());
    }

    @Override
    public PostView detail(PostAggregate post, String viewer, boolean showContact) {
        ProfileEntity author = "campus".equals(post.authorId()) ? null : profiles.get(post.authorId());
        return new PostView(post, author, interactions.status(post.id(), viewer), post.visibleContactAccount(viewer, showContact));
    }
}
