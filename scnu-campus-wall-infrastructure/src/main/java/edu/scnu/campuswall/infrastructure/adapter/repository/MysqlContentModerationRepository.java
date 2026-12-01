package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IContentModerationRepository;
import edu.scnu.campuswall.domain.post.model.entity.ModerationContentEntity;
import edu.scnu.campuswall.infrastructure.dao.IPostDao;
import edu.scnu.campuswall.infrastructure.dao.IInteractionDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import edu.scnu.campuswall.infrastructure.dao.ITaskDao;
import edu.scnu.campuswall.infrastructure.dao.po.PostPO;
import edu.scnu.campuswall.infrastructure.dao.po.CommentPO;
import edu.scnu.campuswall.infrastructure.dao.po.PostMediaPO;
import edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO;
import edu.scnu.campuswall.infrastructure.dao.po.MediaPO;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.Objects;

@Repository
public class MysqlContentModerationRepository implements IContentModerationRepository {
    private final IPostDao posts;
    private final IInteractionDao comments;
    private final IProfileDao users;
    private final IMediaDao media;
    private final ITaskDao tasks;
    public MysqlContentModerationRepository(IPostDao posts, IInteractionDao comments, IProfileDao users,
            IMediaDao media, ITaskDao tasks) {
        this.posts = posts;
        this.comments = comments;
        this.users = users;
        this.media = media;
        this.tasks = tasks;
    }
    @Override
    public PageVO<ModerationContentEntity> listPosts(String keyword, int size, PagePositionVO cursor) {
        List<PostPO> rows = posts.listPostsForModeration(keyword, size + 1, cursor);
        List<PostPO> selected = rows.stream().limit(size).toList();
        if (selected.isEmpty()) return new PageVO<>(List.of(), false);
        Map<String, String> authors = authors(selected.stream().map(PostPO::getAuthorId).distinct().toList());
        List<PostMediaPO> relations = posts.listPostMediaByPostIds(selected.stream().map(PostPO::getId).toList());
        Map<String, String> codes = mediaCodes(relations.stream().map(PostMediaPO::getMediaId).distinct().toList());
        Map<String, List<String>> images = new HashMap<>();
        for (PostMediaPO relation : relations) {
            String code = codes.get(relation.getMediaId());
            if (code != null) images.computeIfAbsent(relation.getPostId(), (String ignored) -> new ArrayList<String>()).add(code);
        }
        List<ModerationContentEntity> items = selected.stream().map((PostPO row) -> new ModerationContentEntity(
                row.getId(), row.getId(), authors.get(row.getAuthorId()), row.getContent(),
                images.getOrDefault(row.getId(), List.of()), row.getCreateTime())).toList();
        return page(items, rows.size() > size);
    }
    @Override
    public PageVO<ModerationContentEntity> listComments(String keyword, String postId, int size, PagePositionVO cursor) {
        List<CommentPO> rows = comments.listCommentsForModeration(keyword, postId, size + 1, cursor);
        List<CommentPO> selected = rows.stream().limit(size).toList();
        if (selected.isEmpty()) return new PageVO<>(List.of(), false);
        Map<String, String> authors = authors(selected.stream().map(CommentPO::getAuthorId).distinct().toList());
        Map<String, String> codes = mediaCodes(selected.stream().map(CommentPO::getMediaId).filter(Objects::nonNull).distinct().toList());
        List<ModerationContentEntity> items = selected.stream().map((CommentPO row) -> new ModerationContentEntity(
                row.getId(), row.getPostId(), authors.get(row.getAuthorId()), row.getContent(),
                codes.containsKey(row.getMediaId()) ? List.of(codes.get(row.getMediaId())) : List.of(), row.getCreateTime())).toList();
        return page(items, rows.size() > size);
    }
    @Override
    public boolean removePost(String postId) {
        PostPO row = posts.getPostById(postId, true);
        if (row == null || Boolean.TRUE.equals(row.getDeleted())) return false;
        posts.updatePostDeleted(postId);
        tasks.insertTask("post_search_sync", postId);
        return true;
    }
    private Map<String, String> authors(List<String> ids) {
        Map<String, String> result = new HashMap<>();
        for (CampusUserPO row : users.listUsersByIds(ids)) result.put(row.getId(), row.getUserCode());
        return result;
    }
    private Map<String, String> mediaCodes(List<String> ids) {
        Map<String, String> result = new HashMap<>();
        if (!ids.isEmpty()) for (MediaPO row : media.listMediaByIds(ids)) result.put(row.getId(), row.getMediaCode());
        return result;
    }
    private PageVO<ModerationContentEntity> page(List<ModerationContentEntity> items, boolean more) {
        ModerationContentEntity last = items.get(items.size() - 1);
        return new PageVO<>(items, more, more ? new PagePositionVO(0, 0, last.createdAt(), last.id()) : null);
    }
    @Override
    public edu.scnu.campuswall.types.paging.NumberedPageVO<ModerationContentEntity> listPostsPage(String keyword, int size, int page) {
        long total = posts.countPostsForModeration(keyword);
        if (total == 0) return new edu.scnu.campuswall.types.paging.NumberedPageVO<>(List.of(), 0);
        List<PostPO> rows = posts.listPostsForModerationPage(keyword, size, edu.scnu.campuswall.types.paging.Pagination.offset(page, size));
        List<PostPO> selected = rows.stream().limit(size).toList();
        if (selected.isEmpty()) return new edu.scnu.campuswall.types.paging.NumberedPageVO<>(List.of(), total);
        Map<String, String> authors = authors(selected.stream().map(PostPO::getAuthorId).distinct().toList());
        List<PostMediaPO> relations = posts.listPostMediaByPostIds(selected.stream().map(PostPO::getId).toList());
        Map<String, String> codes = mediaCodes(relations.stream().map(PostMediaPO::getMediaId).distinct().toList());
        Map<String, List<String>> images = new HashMap<>();
        for (PostMediaPO relation : relations) {
            String code = codes.get(relation.getMediaId());
            if (code != null) images.computeIfAbsent(relation.getPostId(), (String ignored) -> new ArrayList<String>()).add(code);
        }
        List<ModerationContentEntity> items = selected.stream().map((PostPO row) -> new ModerationContentEntity(
                row.getId(), row.getId(), authors.get(row.getAuthorId()), row.getContent(),
                images.getOrDefault(row.getId(), List.of()), row.getCreateTime())).toList();
        return new edu.scnu.campuswall.types.paging.NumberedPageVO<>(items, total);
    }
    @Override
    public edu.scnu.campuswall.types.paging.NumberedPageVO<ModerationContentEntity> listCommentsPage(String keyword, String postId, int size, int page) {
        long total = comments.countCommentsForModeration(keyword, postId);
        if (total == 0) return new edu.scnu.campuswall.types.paging.NumberedPageVO<>(List.of(), 0);
        List<CommentPO> rows = comments.listCommentsForModerationPage(keyword, postId, size, edu.scnu.campuswall.types.paging.Pagination.offset(page, size));
        List<CommentPO> selected = rows.stream().limit(size).toList();
        if (selected.isEmpty()) return new edu.scnu.campuswall.types.paging.NumberedPageVO<>(List.of(), total);
        Map<String, String> authors = authors(selected.stream().map(CommentPO::getAuthorId).distinct().toList());
        Map<String, String> codes = mediaCodes(selected.stream().map(CommentPO::getMediaId).filter(Objects::nonNull).distinct().toList());
        List<ModerationContentEntity> items = selected.stream().map((CommentPO row) -> new ModerationContentEntity(
                row.getId(), row.getPostId(), authors.get(row.getAuthorId()), row.getContent(),
                codes.containsKey(row.getMediaId()) ? List.of(codes.get(row.getMediaId())) : List.of(), row.getCreateTime())).toList();
        return new edu.scnu.campuswall.types.paging.NumberedPageVO<>(items, total);
    }
}
