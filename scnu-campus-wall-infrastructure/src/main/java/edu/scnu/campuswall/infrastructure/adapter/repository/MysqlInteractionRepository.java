package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.types.paging.Pagination;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.adapter.repository.IInteractionRepository;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.CommentThreadVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.infrastructure.dao.CampusIds;
import edu.scnu.campuswall.infrastructure.dao.IInteractionDao;
import edu.scnu.campuswall.infrastructure.dao.po.CommentPO;
import edu.scnu.campuswall.infrastructure.dao.po.CommentReactionPO;
import edu.scnu.campuswall.infrastructure.dao.po.PostInteractionPO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.HashMap;

@Repository
public class MysqlInteractionRepository implements IInteractionRepository {
    private final CampusIds db;
    private final IInteractionDao interactions;

    public MysqlInteractionRepository(CampusIds db, IInteractionDao interactions) {
        this.db = db;
        this.interactions = interactions;
    }

    @Override
    public boolean setLike(String postId, String user, boolean active) {
        String userId = db.userId(user);
        if (!active) {
            return interactions.deletePostLike(postId, userId) == 1;
        }
        try {
            return interactions.insertPostLike(postId, userId) == 1;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    @Override
    public boolean setFavorite(String postId, String user, boolean active) {
        String userId = db.userId(user);
        if (!active) {
            return interactions.deletePostFavorite(postId, userId) == 1;
        }
        try {
            return interactions.insertPostFavorite(postId, userId) == 1;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    @Override
    public boolean setCommentLike(String commentId, String user, boolean active) {
        String userId = db.userId(user);
        if (!active) {
            return interactions.deleteCommentLike(commentId, userId) == 1;
        }
        try {
            return interactions.insertCommentLike(commentId, userId) == 1;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    @Override
    public Map<String, InteractionVO> statuses(List<String> postIds, String user) {
        if (postIds.isEmpty()) {
            return Map.of();
        }
        HashMap<String, InteractionVO> result = new java.util.HashMap<String, InteractionVO>();
        for (PostInteractionPO row : interactions.listPostInteractionsByPostIds(postIds, user == null ? null : db.userId(user))) {
            result.put(row.getId(), toInteraction(row));
        }
        return result;
    }

    @Override
    public InteractionVO status(String postId, String user) {
        PostInteractionPO row = interactions.getPostInteractionByPostId(postId, user == null ? null : db.userId(user));
        return toInteraction(row);
    }

    private InteractionVO toInteraction(PostInteractionPO row) {
        return new InteractionVO(row.getLikes().intValue(), row.getComments().intValue(),
                row.getLiked(), row.getFavorited());
    }

    @Override
    public PageVO<CommentThreadVO> commentThreads(String postId, boolean byHeat, int page, int size, PagePositionVO cursor) {
        long offset = Pagination.offset(page, size);
        List<CommentPO> rows = interactions.listRootCommentsByPostId(postId, byHeat, size + 1, offset, cursor);
        List<CommentEntity> roots = rows.stream().limit(size).map(this::toComment).toList();
        if (roots.isEmpty()) {
            return new PageVO<>(List.of(), false);
        }
        Map<String, List<CommentEntity>> replies =
                interactions.listRepliesByRootIds(postId, roots.stream().map(CommentEntity::id).toList())
                .stream().map(this::toComment).collect(Collectors.groupingBy(CommentEntity::parentId));
        List<CommentThreadVO> threads = roots.stream()
                .map((CommentEntity root) -> new CommentThreadVO(root, List.copyOf(replies.getOrDefault(root.id(), List.of())))).toList();
        boolean more = rows.size() > size;
        CommentEntity last = roots.isEmpty() ? null : roots.get(roots.size() - 1);
        return new PageVO<>(threads, more, more ? new PagePositionVO(0, byHeat ? rows.get(size - 1).getHeat() : 0,
                last.createdAt(), last.id()) : null);
    }

    @Override
    public Optional<CommentEntity> findComment(String id) {
        return Optional.ofNullable(interactions.getCommentById(id)).map(this::toComment);
    }

    private CommentEntity toComment(CommentPO row) {
        String media = row.getMediaCode();
        return new CommentEntity(row.getId(), row.getPostId(), row.getUserCode(),
                row.getRootCommentId(), row.getReplyToCommentId(), row.getContent(),
                media == null ? List.of() : List.of(media),
                row.getCreateTime());
    }

    @Override
    public CommentReactionVO commentReaction(String commentId, String user) {
        CommentReactionPO row = interactions.getCommentReactionByCommentId(commentId, user == null ? null : db.userId(user));
        return new CommentReactionVO(row.getLikes().intValue(), row.getLiked());
    }

    @Override
    public CommentEntity insertComment(CommentEntity comment) {
        interactions.insertComment(comment.id(), comment.postId(), db.userId(comment.authorId()), comment.parentId(),
                comment.replyToId(), comment.content(), comment.images().isEmpty() ? null : db.mediaId(comment.images().get(0)));
        return findComment(comment.id()).orElseThrow();
    }

}
