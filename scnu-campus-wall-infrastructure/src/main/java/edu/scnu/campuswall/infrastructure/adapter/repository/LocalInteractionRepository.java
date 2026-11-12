package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IInteractionRepository;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.*;

@Repository
@Profile("test-memory")
public class LocalInteractionRepository implements IInteractionRepository {
    private final Map<String, Set<String>> likes = new HashMap<>();
    private final Map<String, Set<String>> favorites = new HashMap<>();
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
        return set(favorites.computeIfAbsent(user, id -> new LinkedHashSet<>()), postId, active);
    }

    @Override
    public synchronized InteractionVO status(String postId, String user) {
        Set<String> postLikes = likes.getOrDefault(postId, Set.of());
        boolean liked = user != null && postLikes.contains(user);
        boolean favorited = user != null && favorites.getOrDefault(user, Set.of()).contains(postId);
        return new InteractionVO(postLikes.size(), byPost.getOrDefault(postId, List.of()).size(), liked, favorited);
    }

    @Override
    public synchronized List<String> favoritePosts(String user) {
        var selected = new ArrayList<>(favorites.getOrDefault(user, Set.of()));
        Collections.reverse(selected);
        return selected;
    }

    @Override
    public synchronized List<CommentEntity> comments(String postId) {
        return List.copyOf(byPost.getOrDefault(postId, List.of()));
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
        var comment = new CommentEntity(java.util.UUID.randomUUID().toString(), postId, user, parentId, replyToId, content, images, Instant.now());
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
