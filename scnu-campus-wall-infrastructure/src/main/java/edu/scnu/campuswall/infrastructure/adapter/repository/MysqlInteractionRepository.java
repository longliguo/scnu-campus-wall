package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.types.paging.Pagination;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.adapter.repository.IInteractionRepository;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.CommentThreadVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import edu.scnu.campuswall.infrastructure.dao.IInteractionDao;
import org.springframework.dao.DuplicateKeyException;
import edu.scnu.campuswall.infrastructure.dao.po.CommentPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.HashSet;
import java.util.ArrayList;
import edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO;
import edu.scnu.campuswall.infrastructure.dao.po.MediaPO;
import java.util.stream.Collectors;
import java.util.HashMap;

@Repository
public class MysqlInteractionRepository implements IInteractionRepository {
    private final IProfileDao userIds;
    private final IMediaDao mediaIds;
    private final IInteractionDao interactions;

    public MysqlInteractionRepository(IProfileDao userIds, IMediaDao mediaIds, IInteractionDao interactions) {
        this.userIds = userIds;
        this.mediaIds = mediaIds;
        this.interactions = interactions;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public boolean setLike(String postId, String user, boolean active) {
        String userId = java.util.Objects.requireNonNull(userIds.getUserIdByCode(user));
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
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public boolean setFavorite(String postId, String user, boolean active) {
        String userId = java.util.Objects.requireNonNull(userIds.getUserIdByCode(user));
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
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public boolean setCommentLike(String commentId, String user, boolean active) {
        String userId = java.util.Objects.requireNonNull(userIds.getUserIdByCode(user));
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
        List<Long> likes = interactions.countPostLikesByPostIds(postIds);
        List<Long> comments = interactions.countCommentsByPostIds(postIds);
        String userId = user == null ? null : java.util.Objects.requireNonNull(userIds.getUserIdByCode(user));
        Set<String> liked = userId == null ? Set.of() : new HashSet<String>(interactions.listLikedPostIdsByUserId(postIds, userId));
        Set<String> favorited = userId == null ? Set.of() : new HashSet<String>(interactions.listFavoritePostIdsByUserId(postIds, userId));
        Map<String, InteractionVO> result = new HashMap<String, InteractionVO>();
        for (int index = 0; index < postIds.size(); index++) {
            String postId = postIds.get(index);
            result.put(postId, new InteractionVO(likes.get(index).intValue(), comments.get(index).intValue(),
                    liked.contains(postId), favorited.contains(postId)));
        }
        return result;
    }

    @Override
    public InteractionVO status(String postId, String user) {
        return statuses(List.of(postId), user).get(postId);
    }

    @Override
    public PageVO<CommentThreadVO> commentThreads(String postId, boolean byHeat, int page, int size, PagePositionVO cursor) {
        long offset = Pagination.offset(page, size);
        List<CommentPO> rows = interactions.listRootCommentsByPostId(postId, byHeat, size + 1, offset, cursor);
        List<CommentPO> selected = rows.subList(0, Math.min(size, rows.size()));
        if (selected.isEmpty()) return new PageVO<>(List.of(), false);
        List<CommentPO> combined = new ArrayList<CommentPO>(selected);
        combined.addAll(interactions.listReplyPreviewsByRootIds(postId, selected.stream().map(CommentPO::getId).toList(), CommentThreadVO.PREVIEW_SIZE + 1));
        List<CommentEntity> assembled = toComments(combined);
        List<CommentEntity> roots = assembled.subList(0, selected.size());
        Map<String, List<CommentEntity>> replies = assembled.subList(selected.size(), assembled.size()).stream()
                .collect(Collectors.groupingBy(CommentEntity::parentId));
        List<CommentThreadVO> threads = roots.stream()
                .map((CommentEntity root) -> preview(root, replies.getOrDefault(root.id(), List.of()))).toList();
        boolean more = rows.size() > size;
        CommentEntity last = roots.get(roots.size() - 1);
        long heat = more && byHeat ? interactions.countCommentHeatById(last.id()) : 0;
        return new PageVO<>(threads, more, more ? new PagePositionVO(0, heat, last.createdAt(), last.id()) : null);
    }

    @Override
    public Optional<CommentEntity> findComment(String id) {
        CommentPO row = interactions.getCommentById(id);
        return row == null ? Optional.empty() : toComments(List.of(row)).stream()
                .filter((CommentEntity comment) -> comment.authorId() != null).findFirst();
    }

    @Override
    public Optional<CommentEntity> lockComment(String id) {
        CommentPO row = interactions.getCommentByIdForUpdate(id);
        return row == null ? Optional.empty() : toComments(List.of(row)).stream()
                .filter((CommentEntity comment) -> comment.authorId() != null).findFirst();
    }

    private List<CommentEntity> toComments(List<CommentPO> rows) {
        if (rows.isEmpty()) return List.of();
        Map<String, String> authors = new HashMap<String, String>();
        for (CampusUserPO user : userIds.listUsersByIds(rows.stream().map(CommentPO::getAuthorId).distinct().toList())) {
            authors.put(user.getId(), user.getUserCode());
        }
        List<String> mediaKeys = rows.stream().map(CommentPO::getMediaId).filter(java.util.Objects::nonNull).distinct().toList();
        Map<String, String> media = new HashMap<String, String>();
        if (!mediaKeys.isEmpty()) {
            for (MediaPO item : mediaIds.listMediaByIds(mediaKeys)) media.put(item.getId(), item.getMediaCode());
        }
        return rows.stream().map((CommentPO row) -> {
            String code = media.get(row.getMediaId());
            return new CommentEntity(row.getId(), row.getPostId(), authors.get(row.getAuthorId()),
                    row.getRootCommentId(), row.getReplyToCommentId(), row.getContent(),
                    code == null ? List.of() : List.of(code), row.getCreateTime());
        }).toList();
    }

    @Override
    public List<CommentEntity> findComments(List<String> ids) {
        return ids.isEmpty() ? List.of() : toComments(interactions.listCommentsByIds(ids));
    }

    @Override
    public Map<String, CommentReactionVO> commentReactions(List<String> ids, String user) {
        if (ids.isEmpty()) return Map.of();
        List<Long> counts = interactions.countCommentLikesByIds(ids);
        String userId = user == null ? null : java.util.Objects.requireNonNull(userIds.getUserIdByCode(user));
        Set<String> liked = userId == null ? Set.of() : new HashSet<String>(interactions.listLikedCommentIdsByUserId(ids, userId));
        Map<String, CommentReactionVO> result = new HashMap<String, CommentReactionVO>();
        for (int index = 0; index < ids.size(); index++) {
            result.put(ids.get(index), new CommentReactionVO(counts.get(index).intValue(), liked.contains(ids.get(index))));
        }
        return result;
    }

    @Override
    public CommentReactionVO commentReaction(String commentId, String user) {
        long likes = interactions.countCommentLikesById(commentId);
        boolean liked = user != null && interactions.getCommentLikedByUserId(commentId,
                java.util.Objects.requireNonNull(userIds.getUserIdByCode(user)));
        return new CommentReactionVO((int) likes, liked);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public CommentEntity insertComment(CommentEntity comment) {
        CommentPO row = new CommentPO();
        row.setId(comment.id());
        row.setPostId(comment.postId());
        row.setAuthorId(java.util.Objects.requireNonNull(userIds.getUserIdByCode(comment.authorId())));
        row.setRootCommentId(comment.parentId());
        row.setReplyToCommentId(comment.replyToId());
        row.setContent(comment.content());
        row.setMediaId(comment.images().isEmpty() ? null
                : java.util.Objects.requireNonNull(mediaIds.getReadyMediaIdByCode(comment.images().get(0))));
        interactions.insertComment(row);
        return findComment(comment.id()).orElseThrow();
    }

    private CommentThreadVO preview(CommentEntity root, List<CommentEntity> rows) {
        List<CommentEntity> items = rows.stream().limit(CommentThreadVO.PREVIEW_SIZE).toList();
        boolean more = rows.size() > CommentThreadVO.PREVIEW_SIZE;
        CommentEntity last = items.isEmpty() ? null : items.get(items.size() - 1);
        return new CommentThreadVO(root, items, more,
                more ? new PagePositionVO(0, 0, last.createdAt(), last.id()) : null);
    }

    @Override
    public PageVO<CommentEntity> replies(String postId, String rootId, int size, PagePositionVO cursor) {
        Pagination.offset(1, size);
        List<CommentPO> rows = interactions.listRepliesByRootId(postId, rootId, size + 1, cursor);
        List<CommentEntity> items = toComments(rows.subList(0, Math.min(size, rows.size())));
        boolean more = rows.size() > size;
        CommentEntity last = items.isEmpty() ? null : items.get(items.size() - 1);
        return new PageVO<>(items, more, more ? new PagePositionVO(0, 0, last.createdAt(), last.id()) : null);
    }

}
