package edu.scnu.campuswall.test.support;

import edu.scnu.campuswall.domain.post.adapter.repository.IContentModerationRepository;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.entity.ModerationContentEntity;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalPostRepository;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalInteractionRepository;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import java.util.List;

public class MemoryContentModerationRepository implements IContentModerationRepository {
    private final LocalPostRepository posts;
    private final LocalInteractionRepository comments;
    public MemoryContentModerationRepository(LocalPostRepository posts, LocalInteractionRepository comments) {
        this.posts = posts;
        this.comments = comments;
    }
    @Override
    public PageVO<ModerationContentEntity> listPosts(String keyword, int size, PagePositionVO cursor) {
        return MemoryPagination.seek(posts.matching(null, "", null)
                .filter((PostAggregate post) -> post.content().contains(keyword) || post.id().equals(keyword) || post.authorId().equals(keyword))
                .map((PostAggregate post) -> new ModerationContentEntity(post.id(), post.id(), post.authorId(), post.content(), post.images(), post.createdAt())),
                cursor, 1, size, (ModerationContentEntity item) -> new PagePositionVO(0, 0, item.createdAt(), item.id()));
    }
    @Override
    public PageVO<ModerationContentEntity> listComments(String keyword, String postId, int size, PagePositionVO cursor) {
        return MemoryPagination.seek(comments.moderationComments().stream()
                .filter((CommentEntity comment) -> postId == null || postId.isEmpty() || comment.postId().equals(postId))
                .filter((CommentEntity comment) -> posts.find(comment.postId()).filter((PostAggregate post) -> !post.removed()).isPresent())
                .filter((CommentEntity comment) -> comment.content().contains(keyword))
                .map((CommentEntity comment) -> new ModerationContentEntity(comment.id(), comment.postId(), comment.authorId(), comment.content(), comment.images(), comment.createdAt())),
                cursor, 1, size, (ModerationContentEntity item) -> new PagePositionVO(0, 0, item.createdAt(), item.id()));
    }
    @Override
    public boolean removePost(String id) {
        PostAggregate post = posts.find(id).orElse(null);
        if (post == null || post.removed()) return false;
        posts.remove(id, post.authorId());
        return true;
    }
    @Override
    public edu.scnu.campuswall.types.paging.NumberedPageVO<ModerationContentEntity> listPostsPage(String keyword, int size, int page) {
        return MemoryPagination.numbered(posts.matching(null, "", null)
                .filter((PostAggregate post) -> post.content().contains(keyword) || post.id().equals(keyword) || post.authorId().equals(keyword))
                .map((PostAggregate post) -> new ModerationContentEntity(post.id(), post.id(), post.authorId(), post.content(), post.images(), post.createdAt())),
                page, size, (ModerationContentEntity item) -> new PagePositionVO(0, 0, item.createdAt(), item.id()));
    }

    @Override
    public edu.scnu.campuswall.types.paging.NumberedPageVO<ModerationContentEntity> listCommentsPage(String keyword, String postId, int size, int page) {
        return MemoryPagination.numbered(comments.moderationComments().stream()
                .filter((CommentEntity comment) -> postId == null || postId.isEmpty() || comment.postId().equals(postId))
                .filter((CommentEntity comment) -> posts.find(comment.postId()).filter((PostAggregate post) -> !post.removed()).isPresent())
                .filter((CommentEntity comment) -> comment.content().contains(keyword))
                .map((CommentEntity comment) -> new ModerationContentEntity(comment.id(), comment.postId(), comment.authorId(), comment.content(), comment.images(), comment.createdAt())),
                page, size, (ModerationContentEntity item) -> new PagePositionVO(0, 0, item.createdAt(), item.id()));
    }
}
