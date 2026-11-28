package edu.scnu.campuswall.trigger.http;

import edu.scnu.campuswall.trigger.http.mapper.PageCursorHttpMapper;
import edu.scnu.campuswall.api.dto.PageResponseDTO;
import edu.scnu.campuswall.api.dto.PostDTO.PostResponseDTO;
import edu.scnu.campuswall.cases.community.model.PostView;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import org.springframework.stereotype.Component;

/** 仅转换已组装的展示数据，不发起领域查询。 */
@Component
public class PostResponseMapper {
    PageResponseDTO<PostResponseDTO> page(PageVO<PostView> source, String viewer) {
        return new PageResponseDTO<>(source.items().stream()
                .map((PostView view) -> dto(view, viewer, false)).toList(), source.hasMore(), PageCursorHttpMapper.encode(source.nextCursor()));
    }

    PostResponseDTO dto(PostView view, String viewer, boolean detail) {
        PostAggregate post = view.post();
        ProfileEntity author = view.author();
        InteractionVO reaction = view.reaction();
        return new PostResponseDTO(post.id(), post.authorId(), author == null ? "校园墙" : author.nickname(),
                author == null ? "" : MediaHttpMapper.url(author.avatar()), post.category().code(), post.category().label(),
                post.content(), MediaHttpMapper.urls(post.images()), post.contactType(),
                detail && viewer != null ? post.contactAccount() : "", post.pinned(), post.createdAt(), post.views(),
                reaction.likes(), reaction.comments(), reaction.liked(), reaction.favorited(),
                author != null && "verified".equals(author.verification()));
    }
}
