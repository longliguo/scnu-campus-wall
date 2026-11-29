package edu.scnu.campuswall.cases.community.model;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import java.util.List;
/** 已组装的评论展示数据，入口只负责协议转换。 */
public record CommentView(CommentEntity comment, ProfileEntity author, CommentReactionVO reaction,
        boolean postAuthor, ProfileEntity replyAuthor, boolean replyToPostAuthor,
        List<CommentView> replies, boolean repliesHasMore, PagePositionVO repliesNextCursor) {
    public CommentView { replies = List.copyOf(replies); }
}
