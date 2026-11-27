package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.domain.community.model.PageVO;
import edu.scnu.campuswall.domain.post.adapter.repository.IInteractionRepository;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.CommentThreadVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Repository
@Profile("test-memory")
public class LocalInteractionRepository implements IInteractionRepository {
    private final Map<String, Set<String>> likes = new HashMap<>();
    private final Map<String, Map<String, PageCursor>> favorites = new HashMap<>();
    private final Map<String, CommentEntity> comments = new LinkedHashMap<>();
    private final Map<String, Set<String>> commentLikes = new HashMap<>();
    private final Map<String, List<CommentEntity>> byPost = new HashMap<>();
    private final Map<String, Map<String, Report>> reports = new HashMap<>();
    private final List<Feedback> feedback = new ArrayList<>();

    private record Feedback(String user, String content) {}
    private record Report(String type, String reason, List<String> images) {}

    @Override
    public synchronized boolean setLike(String postId, String user, boolean active) {
        return set(likes.computeIfAbsent(postId, id -> new HashSet<>()), user, active);
    }

    @Override
    public synchronized boolean setFavorite(String postId, String user, boolean active) {
        Map<String, PageCursor> selected = favorites.computeIfAbsent(user, id -> new HashMap<>());
        return active ? selected.putIfAbsent(postId, new PageCursor(0, 0, Instant.now(), postId)) == null
                : selected.remove(postId) != null;
    }

    @Override
    public synchronized InteractionVO status(String postId, String user) {
        Set<String> postLikes = likes.getOrDefault(postId, Set.of());
        boolean liked = user != null && postLikes.contains(user);
        boolean favorited = user != null && favorites.getOrDefault(user, Map.of()).containsKey(postId);
        return new InteractionVO(postLikes.size(), byPost.getOrDefault(postId, List.of()).size(), liked, favorited);
    }

    synchronized Map<String, PageCursor> favoritePosts(String user) {
        return Map.copyOf(favorites.getOrDefault(user, Map.of()));
    }

    @Override
    public synchronized PageVO<CommentThreadVO> commentThreads(String postId, boolean byHeat, int page, int size, PageCursor cursor) {
        List<CommentEntity> all = byPost.getOrDefault(postId, List.of());
        Comparator<CommentEntity> chronological =
                Comparator.comparing(CommentEntity::createdAt).thenComparing(CommentEntity::id);
        Map<String, List<CommentEntity>> replies =
                all.stream().filter(comment -> comment.parentId() != null).sorted(chronological)
                .collect(Collectors.groupingBy(CommentEntity::parentId));
        PageVO<CommentEntity> roots =
                PageVO.seek(all.stream().filter(comment -> comment.parentId() == null), cursor, page, size,
                root -> new PageCursor(0, byHeat ? (long) replies.getOrDefault(root.id(), List.of()).size()
                        + commentLikes.getOrDefault(root.id(), Set.of()).size() : 0, root.createdAt(), root.id()));
        List<CommentThreadVO> threads = roots.items().stream()
                .map(root -> new CommentThreadVO(root, List.copyOf(replies.getOrDefault(root.id(), List.of())))).toList();
        return new PageVO<>(threads, roots.hasMore(), roots.nextCursor());
    }

    @Override
    public synchronized Optional<CommentEntity> findComment(String id) {
        return Optional.ofNullable(comments.get(id));
    }

    @Override
    public synchronized boolean setCommentLike(String commentId, String user, boolean active) {
        return set(commentLikes.computeIfAbsent(commentId, id -> new HashSet<>()), user, active);
    }

    @Override
    public synchronized CommentReactionVO commentReaction(String commentId, String user) {
        Set<String> votes = commentLikes.getOrDefault(commentId, Set.of());
        return new CommentReactionVO(votes.size(), user != null && votes.contains(user));
    }

    @Override
    public synchronized CommentEntity addComment(String postId, String user, String parentId, String replyToId, String content,
                                                  List<String> images) {
        CommentEntity comment =
                new CommentEntity(java.util.UUID.randomUUID().toString(), postId, user, parentId, replyToId, content, images, Instant.now());
        comments.put(comment.id(), comment);
        byPost.computeIfAbsent(postId, id -> new ArrayList<>()).add(comment);
        return comment;
    }

    @Override
    public synchronized boolean report(String postId, String user, String type, String reason, List<String> images) {
        return reports.computeIfAbsent(postId, id -> new HashMap<>())
                .putIfAbsent(user, new Report(type, reason, List.copyOf(images))) == null;
    }

    @Override
    public synchronized void feedback(String user, String content) {
        feedback.add(new Feedback(user, content));
    }

    private static <T> boolean set(Set<T> values, T value, boolean active) {
        return active ? values.add(value) : values.remove(value);
    }
}
