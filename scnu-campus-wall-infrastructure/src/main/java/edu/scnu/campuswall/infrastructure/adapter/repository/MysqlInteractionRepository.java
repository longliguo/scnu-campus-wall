package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IInteractionRepository;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.infrastructure.dao.CampusJdbc;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
@Profile("local")
public class MysqlInteractionRepository implements IInteractionRepository {
    private static final String COMMENT = """
            SELECT c.*, u.user_code, m.media_code FROM post_comment c
            JOIN campus_user u ON u.id = c.author_id LEFT JOIN media_object m ON m.id = c.media_id
            """;
    private final CampusJdbc db;

    public MysqlInteractionRepository(CampusJdbc db) {
        this.db = db;
    }

    @Override
    public boolean setLike(String postId, String user, boolean active) {
        return relation("post_like", "post_id", postId, user, active);
    }

    @Override
    public boolean setFavorite(String postId, String user, boolean active) {
        return relation("post_favorite", "post_id", postId, user, active);
    }

    @Override
    public boolean setCommentLike(String commentId, String user, boolean active) {
        return relation("comment_like", "comment_id", commentId, user, active);
    }

    private boolean relation(String table, String target, String id, String user, boolean active) {
        String userId = db.userId(user);
        if (!active) {
            return db.sql("DELETE FROM " + table + " WHERE " + target + " = ? AND user_id = ?", id, userId)
                    .update() == 1;
        }
        try {
            return db.sql("INSERT INTO " + table + " (" + target + ", user_id) VALUES (?, ?)", id, userId)
                    .update() == 1;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    @Override
    public InteractionVO status(String postId, String user) {
        String userId = user == null ? null : db.userId(user);
        return db.sql("""
                SELECT (SELECT COUNT(*) FROM post_like WHERE post_id = ?) AS likes,
                       (SELECT COUNT(*) FROM post_comment WHERE post_id = ?) AS comments,
                       EXISTS(SELECT 1 FROM post_like WHERE post_id = ? AND user_id = ?) AS liked,
                       EXISTS(SELECT 1 FROM post_favorite WHERE user_id = ? AND post_id = ?) AS favorited
                """, postId, postId, postId, userId, userId, postId).query((rs, row) ->
                new InteractionVO(rs.getInt("likes"), rs.getInt("comments"), rs.getBoolean("liked"),
                        rs.getBoolean("favorited"))).single();
    }

    @Override
    public List<String> favoritePosts(String user) {
        return db.sql("""
                SELECT f.post_id FROM post_favorite f JOIN post p ON p.id = f.post_id
                WHERE f.user_id = ? AND p.remove_time IS NULL ORDER BY f.create_time DESC, f.id DESC
                """, db.userId(user)).query(String.class).list();
    }

    @Override
    public List<CommentEntity> comments(String postId) {
        return selectComments(" WHERE c.post_id = ? ORDER BY c.create_time, c.id", postId);
    }

    @Override
    public Optional<CommentEntity> findComment(String id) {
        return selectComments(" WHERE c.id = ?", id).stream().findFirst();
    }

    private List<CommentEntity> selectComments(String filter, String id) {
        return db.sql(COMMENT + filter, id).query((rs, row) -> {
            String media = rs.getString("media_code");
            return new CommentEntity(rs.getString("id"), rs.getString("post_id"), rs.getString("user_code"),
                    rs.getString("root_comment_id"), rs.getString("reply_to_comment_id"), rs.getString("content"),
                    media == null ? List.of() : List.of(CampusJdbc.imageUrl(media)),
                    rs.getTimestamp("create_time").toInstant());
        }).list();
    }

    @Override
    public CommentReactionVO commentReaction(String commentId, String user) {
        String userId = user == null ? null : db.userId(user);
        return db.sql("""
                SELECT COUNT(*) AS likes, COALESCE(MAX(user_id = ?), 0) AS liked
                FROM comment_like WHERE comment_id = ?
                """, userId, commentId).query((rs, row) ->
                new CommentReactionVO(rs.getInt("likes"), rs.getBoolean("liked"))).single();
    }

    @Override
    public CommentEntity addComment(String postId, String user, String parentId, String replyToId, String content,
                                    List<String> images) {
        String id = db.insert("""
                INSERT INTO post_comment (id, post_id, author_id, root_comment_id, reply_to_comment_id, content, media_id)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, postId, db.userId(user), parentId, replyToId, content,
                images.isEmpty() ? null : db.mediaId(images.get(0)));
        return findComment(id).orElseThrow();
    }

    @Override
    @Transactional
    public boolean report(String postId, String user, String type, String reason, List<String> images) {
        String userId = db.userId(user);
        String id;
        try {
            id = db.insert("INSERT INTO post_report (id, post_id, reporter_id, reason_type, reason) VALUES (?, ?, ?, ?, ?)",
                    postId, userId, type, reason);
        } catch (DuplicateKeyException e) {
            return false;
        }
        for (int i = 0; i < images.size(); i++) {
            db.sql("INSERT INTO report_media (report_id, position_no, media_id) VALUES (?, ?, ?)",
                    id, i + 1, db.mediaId(images.get(i))).update();
        }
        return true;
    }

    @Override
    public void feedback(String user, String content) {
        db.sql("INSERT INTO feedback (user_id, content) VALUES (?, ?)", db.userId(user), content).update();
    }
}
