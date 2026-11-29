package edu.scnu.campuswall.cases.community;
import edu.scnu.campuswall.cases.community.model.CommentView;
import edu.scnu.campuswall.cases.community.model.NotificationView;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.types.paging.PagePositionVO;
/** 评论和通知入口所需的跨领域查询编排。 */
public interface ICommunityViewCase {
    PageVO<CommentView> comments(String postId, String viewer, String sort, int page, int size, PagePositionVO cursor);
    CommentView thread(String postId, String commentId, String viewer);
    PageVO<CommentView> replies(String postId, String rootId, String viewer, int size, PagePositionVO cursor);
    CommentView comment(CommentEntity comment, String viewer);
    PageVO<NotificationView> notifications(String user, String type, boolean unreadOnly, int page, int size, PagePositionVO cursor);
}
