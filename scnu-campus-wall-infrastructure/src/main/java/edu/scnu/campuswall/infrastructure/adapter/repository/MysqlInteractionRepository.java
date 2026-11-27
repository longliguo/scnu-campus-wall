package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.domain.community.model.PageVO;
import edu.scnu.campuswall.domain.post.adapter.repository.IInteractionRepository;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.CommentThreadVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.infrastructure.dao.CampusIds;
import edu.scnu.campuswall.infrastructure.dao.IInteractionDao;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Collectors;
import java.util.HashMap;

@Repository
@Profile("local")
public class MysqlInteractionRepository implements IInteractionRepository {
    private final CampusIds db;
    private final IInteractionDao interactions;

    public MysqlInteractionRepository(CampusIds db, IInteractionDao interactions) {
        this.db = db;
        this.interactions = interactions;
    }

    @Override
    public boolean setLike(String postId, String user, boolean active) {
        return relation("like", postId, user, active);
    }

    @Override
    public boolean setFavorite(String postId, String user, boolean active) {
        return relation("favorite", postId, user, active);
    }

    @Override
    public boolean setCommentLike(String commentId, String user, boolean active) {
        return relation("comment", commentId, user, active);
    }

    private boolean relation(String kind, String id, String user, boolean active) {
        String userId = db.userId(user);
        if (!active) return interactions.removeRelation(kind, id, userId) == 1;
        try { return interactions.addRelation(kind, id, userId) == 1; }
        catch (DuplicateKeyException e) { return false; }
    }

    private boolean bool(Object value) {
        return value instanceof Boolean flag ? flag : ((Number) value).intValue() != 0;
    }

    @Override
    public Map<String, InteractionVO> statuses(List<String> postIds, String user) {
        if (postIds.isEmpty()) {
            return Map.of();
        }
        HashMap<String, InteractionVO> result = new java.util.HashMap<String, InteractionVO>();
        for (Map<String, Object> row : interactions.statuses(postIds, user == null ? null : db.userId(user))) {
            result.put((String) row.get("id"), toInteraction(row));
        }
        return result;
    }

    @Override
    public InteractionVO status(String postId, String user) {
        Map<String, Object> row = interactions.status(postId, user == null ? null : db.userId(user));
        return toInteraction(row);
    }

    private InteractionVO toInteraction(Map<String, Object> row) {
        return new InteractionVO(((Number) row.get("likes")).intValue(), ((Number) row.get("comments")).intValue(),
                bool(row.get("liked")), bool(row.get("favorited")));
    }

    @Override
    public PageVO<CommentThreadVO> commentThreads(String postId, boolean byHeat, int page, int size, PageCursor cursor) {
        long offset = PageVO.offset(page, size);
        List<Map<String, Object>> rows = interactions.commentRoots(postId, byHeat, size + 1, offset, cursor);
        List<CommentEntity> roots = rows.stream().limit(size).map(this::toComment).toList();
        if (roots.isEmpty()) {
            return new PageVO<>(List.of(), false);
        }
        Map<String, List<CommentEntity>> replies =
                interactions.commentReplies(postId, roots.stream().map(CommentEntity::id).toList())
                .stream().map(this::toComment).collect(Collectors.groupingBy(CommentEntity::parentId));
        List<CommentThreadVO> threads = roots.stream()
                .map(root -> new CommentThreadVO(root, List.copyOf(replies.getOrDefault(root.id(), List.of())))).toList();
        boolean more = rows.size() > size;
        CommentEntity last = roots.isEmpty() ? null : roots.get(roots.size() - 1);
        return new PageVO<>(threads, more, more ? new PageCursor(0, byHeat && more ? ((Number) rows.get(size - 1).get("heat")).longValue() : 0,
                last.createdAt(), last.id()).encode() : null);
    }

    @Override
    public Optional<CommentEntity> findComment(String id) {
        return Optional.ofNullable(interactions.findComment(id)).map(this::toComment);
    }

    private CommentEntity toComment(Map<String, Object> row) {
        String media = (String) row.get("media_code");
        return new CommentEntity((String) row.get("id"), (String) row.get("post_id"), (String) row.get("user_code"),
                (String) row.get("root_comment_id"), (String) row.get("reply_to_comment_id"), (String) row.get("content"),
                media == null ? List.of() : List.of(CampusIds.imageUrl(media)),
                ((Timestamp) row.get("create_time")).toInstant());
    }

    @Override
    public CommentReactionVO commentReaction(String commentId, String user) {
        Map<String, Object> row = interactions.commentReaction(commentId, user == null ? null : db.userId(user));
        return new CommentReactionVO(((Number) row.get("likes")).intValue(), bool(row.get("liked")));
    }

    @Override
    public CommentEntity addComment(String postId, String user, String parentId, String replyToId, String content,
                                    List<String> images) {
        String id = UUID.randomUUID().toString();
        interactions.addComment(id, postId, db.userId(user), parentId, replyToId, content,
                images.isEmpty() ? null : db.mediaId(images.get(0)));
        return findComment(id).orElseThrow();
    }

    @Override
    @Transactional
    public boolean report(String postId, String user, String type, String reason, List<String> images) {
        String id = UUID.randomUUID().toString();
        try { interactions.report(id, postId, db.userId(user), type, reason); }
        catch (DuplicateKeyException e) { return false; }
        for (int i = 0; i < images.size(); i++) {
            interactions.reportMedia(id, i + 1, db.mediaId(images.get(i)));
        }
        return true;
    }

    @Override
    public void feedback(String user, String content) {
        interactions.feedback(db.userId(user), content);
    }
}
