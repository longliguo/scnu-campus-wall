package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IPostRemovalRepository;
import edu.scnu.campuswall.infrastructure.dao.IPostRemovalDao;
import edu.scnu.campuswall.infrastructure.dao.IPostDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.ITaskDao;
import edu.scnu.campuswall.infrastructure.dao.po.PostPO;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Objects;

@Repository
public class MysqlPostRemovalRepository implements IPostRemovalRepository {
    private final IPostRemovalDao removal;
    private final IPostDao posts;
    private final IProfileDao users;
    private final ITaskDao tasks;

    public MysqlPostRemovalRepository(IPostRemovalDao removal, IPostDao posts, IProfileDao users, ITaskDao tasks) {
        this.removal = removal;
        this.posts = posts;
        this.users = users;
        this.tasks = tasks;
    }

    @Override
    public void removePostContent(String postId) {
        removal.updateCommentsDeletedByPost(postId);
        removal.updateReportsDeletedByPost(postId);
        removal.deletePostLikesByPost(postId);
        removal.deletePostFavoritesByPost(postId);
        removal.deleteCommentLikesByDeletedComments(postId);
    }

    @Override
    public List<String> removeAuthorContent(String user, String cursor) {
        String userId = Objects.requireNonNull(users.getUserIdByCode(user));
        List<String> ids = removal.listAffectedPostIdsByAuthor(userId, cursor);
        for (String id : ids) {
            PostPO post = Objects.requireNonNull(posts.getPostById(id, true));
            if (userId.equals(post.getAuthorId())) {
                if (!Boolean.TRUE.equals(post.getDeleted())) {
                    posts.updatePostDeleted(id);
                    tasks.insertTask("post_search_sync", id);
                }
                removePostContent(id);
            } else {
                removal.updateCommentsDeletedByAuthor(id, userId);
                removeReplies(id);
            }
        }
        removal.deletePostLikesByUser(userId);
        removal.deletePostFavoritesByUser(userId);
        removal.deleteCommentLikesByUser(userId);
        removal.updateReportsDeletedByUser(userId);
        removal.updateFeedbackDeletedByUser(userId);
        return ids;
    }

    @Override
    public void removeCommentTree(String postId, String commentId) {
        removal.updateCommentDeleted(postId, commentId);
        removeReplies(postId);
    }

    private void removeReplies(String postId) {
        while (removal.updateRepliesDeletedByParent(postId) > 0) {
            // 逐层处理真实回复链，保留原始记录用于溯源。
        }
        removal.deleteCommentLikesByDeletedComments(postId);
    }

    @Override
    public boolean lockCategory(String code) { return removal.getCategoryIdForUpdate(code) != null; }
    @Override
    public long countActivePosts(String category) { return removal.countActivePostsByCategory(category); }
    @Override
    public void removeCategory(String code) { removal.updateCategoryDeleted(code); }
    @Override
    public List<String> activeCategories() { return removal.listActiveCategoryCodes(); }
}
