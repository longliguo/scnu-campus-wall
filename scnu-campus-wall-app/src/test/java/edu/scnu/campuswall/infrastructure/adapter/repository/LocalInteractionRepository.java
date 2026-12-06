package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.types.paging.Pagination;
import edu.scnu.campuswall.test.support.MemoryPagination;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.adapter.repository.IInteractionRepository;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.CommentThreadVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public class LocalInteractionRepository implements IInteractionRepository {
    public synchronized List<CommentEntity> moderationComments() { return List.copyOf(comments.values()); }
    public synchronized void removeModerationComment(String id) {
        CommentEntity removed = comments.remove(id);
        if (removed != null) {
            byPost.getOrDefault(removed.postId(), List.of()).removeIf((CommentEntity comment) -> comment.id().equals(id));
            List<String> replies = comments.values().stream().filter((CommentEntity comment) -> id.equals(comment.replyToId())).map(CommentEntity::id).toList();
            for (String reply : replies) removeModerationComment(reply);
        }
    }
    private final Map<String, Set<String>> likes = new HashMap<>();
    private final Map<String, Map<String, PagePositionVO>> favorites = new HashMap<>();
    private final Map<String, CommentEntity> comments = new LinkedHashMap<>();
    private final Map<String, Set<String>> commentLikes = new HashMap<>();
    private final Map<String, List<CommentEntity>> byPost = new HashMap<>();


    @Override
    public synchronized boolean setLike(String postId, String user, boolean active) {
        return set(likes.computeIfAbsent(postId, (String id) -> new HashSet<>()), user, active);
    }

    @Override
    public synchronized boolean setFavorite(String postId, String user, boolean active) {
        Map<String, PagePositionVO> selected = favorites.computeIfAbsent(user, (String id) -> new HashMap<>());
        return active ? selected.putIfAbsent(postId, new PagePositionVO(0, 0, Instant.now(), postId)) == null
                : selected.remove(postId) != null;
    }

    @Override
    public synchronized InteractionVO status(String postId, String user) {
        Set<String> postLikes = likes.getOrDefault(postId, Set.of());
        boolean liked = user != null && postLikes.contains(user);
        boolean favorited = user != null && favorites.getOrDefault(user, Map.of()).containsKey(postId);
        return new InteractionVO(postLikes.size(), byPost.getOrDefault(postId, List.of()).size(), liked, favorited);
    }

    synchronized Map<String, PagePositionVO> favoritePosts(String user) {
        return Map.copyOf(favorites.getOrDefault(user, Map.of()));
    }

    @Override
    public synchronized PageVO<CommentThreadVO> commentThreads(String postId, boolean byHeat, int page, int size, PagePositionVO cursor) {
        List<CommentEntity> all = byPost.getOrDefault(postId, List.of());
        Comparator<CommentEntity> chronological =
                Comparator.comparing(CommentEntity::createdAt).thenComparing(CommentEntity::id);
        Map<String, List<CommentEntity>> replies =
                all.stream().filter((CommentEntity comment) -> comment.parentId() != null).sorted(chronological)
                .collect(Collectors.groupingBy(CommentEntity::parentId));
        PageVO<CommentEntity> roots =
                MemoryPagination.seek(all.stream().filter((CommentEntity comment) -> comment.parentId() == null), cursor, page, size,
                (CommentEntity root) -> new PagePositionVO(0, byHeat ? (long) replies.getOrDefault(root.id(), List.of()).size()
                        + commentLikes.getOrDefault(root.id(), Set.of()).size() : 0, root.createdAt(), root.id()));
        List<CommentThreadVO> threads = roots.items().stream()
                .map((CommentEntity root) -> preview(root, replies.getOrDefault(root.id(), List.of()))).toList();
        return new PageVO<>(threads, roots.hasMore(), roots.nextCursor());
    }

    @Override
    public synchronized Optional<CommentEntity> findComment(String id) {
        return Optional.ofNullable(comments.get(id));
    }

    @Override
    public synchronized Optional<CommentEntity> lockComment(String id) {
        return findComment(id);
    }

    @Override
    public synchronized boolean setCommentLike(String commentId, String user, boolean active) {
        return set(commentLikes.computeIfAbsent(commentId, (String id) -> new HashSet<>()), user, active);
    }

    @Override
    public synchronized List<CommentEntity> findComments(List<String> ids) {
        return ids.stream().map(comments::get).filter(Objects::nonNull).toList();
    }
    @Override
    public synchronized Map<String, CommentReactionVO> commentReactions(List<String> ids, String user) {
        Map<String, CommentReactionVO> result = new HashMap<String, CommentReactionVO>();
        for (String id : ids) result.put(id, commentReaction(id, user));
        return result;
    }
    @Override
    public synchronized CommentReactionVO commentReaction(String commentId, String user) {
        Set<String> votes = commentLikes.getOrDefault(commentId, Set.of());
        return new CommentReactionVO(votes.size(), user != null && votes.contains(user));
    }

    @Override
    public synchronized CommentEntity insertComment(CommentEntity comment) {
        comments.put(comment.id(), comment);
        byPost.computeIfAbsent(comment.postId(), (String id) -> new ArrayList<>()).add(comment);
        return comment;
    }

    private static <T> boolean set(Set<T> values, T value, boolean active) {
        return active ? values.add(value) : values.remove(value);
    }
    private CommentThreadVO preview(CommentEntity root, List<CommentEntity> rows) {
        List<CommentEntity> items = rows.stream().limit(3).toList();
        boolean more = rows.size() > 3;
        CommentEntity last = items.isEmpty() ? null : items.get(items.size() - 1);
        return new CommentThreadVO(root, items, more,
                more ? new PagePositionVO(0, 0, last.createdAt(), last.id()) : null);
    }

    @Override
    public synchronized PageVO<CommentEntity> replies(String postId, String rootId, int size, PagePositionVO cursor) {
        Pagination.offset(1, size);
        List<CommentEntity> rows = byPost.getOrDefault(postId, List.of()).stream()
                .filter((CommentEntity item) -> rootId.equals(item.parentId()))
                .filter((CommentEntity item) -> cursor == null || item.createdAt().isAfter(cursor.time())
                        || (item.createdAt().equals(cursor.time()) && item.id().compareTo(cursor.id()) > 0))
                .sorted(Comparator.comparing(CommentEntity::createdAt).thenComparing(CommentEntity::id))
                .limit(size + 1L).toList();
        List<CommentEntity> items = rows.stream().limit(size).toList();
        boolean more = rows.size() > size;
        CommentEntity last = items.isEmpty() ? null : items.get(items.size() - 1);
        return new PageVO<>(items, more, more ? new PagePositionVO(0, 0, last.createdAt(), last.id()) : null);
    }

}
