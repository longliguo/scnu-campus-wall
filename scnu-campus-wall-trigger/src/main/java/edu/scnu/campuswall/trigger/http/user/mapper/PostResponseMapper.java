package edu.scnu.campuswall.trigger.http.user.mapper;

import edu.scnu.campuswall.trigger.http.mapper.PageCursorHttpMapper;
import edu.scnu.campuswall.trigger.http.mapper.MediaHttpMapper;
import edu.scnu.campuswall.api.dto.PageResponseDTO;
import edu.scnu.campuswall.api.dto.user.PostDTO.PostResponseDTO;
import edu.scnu.campuswall.cases.community.model.PostView;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import org.springframework.stereotype.Component;

/** 仅转换已组装的展示数据，不发起领域查询。 */
@Component
public class PostResponseMapper {
    public PageResponseDTO<PostResponseDTO> page(PageVO<PostView> source) {
        return new PageResponseDTO<>(source.items().stream()
                .map((PostView view) -> dto(view)).toList(), source.hasMore(), PageCursorHttpMapper.encode(source.nextCursor()));
    }

    public PostResponseDTO dto(PostView view) {
        PostAggregate post = view.post();
        ProfileEntity author = view.author();
        InteractionVO reaction = view.reaction();
        return new PostResponseDTO(post.id(), post.authorId(), author == null ? "校园墙" : author.nickname(),
                author == null ? "" : MediaHttpMapper.url(author.avatar()), post.category().code(), post.category().label(),
                post.content(), MediaHttpMapper.urls(post.images()), post.contactType(),
                view.contactAccount(), post.pinned(), post.createdAt(), post.views(),
                reaction.likes(), reaction.comments(), reaction.liked(), reaction.favorited(),
                author != null && author.isVerified());
    }
}
