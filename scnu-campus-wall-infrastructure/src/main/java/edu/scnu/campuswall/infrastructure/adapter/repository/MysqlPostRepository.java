package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.types.exception.BusinessException;

import edu.scnu.campuswall.types.paging.Pagination;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryVO;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import edu.scnu.campuswall.infrastructure.dao.IPostDao;
import edu.scnu.campuswall.infrastructure.dao.ITaskDao;
import edu.scnu.campuswall.infrastructure.dao.po.PostPO;
import edu.scnu.campuswall.infrastructure.dao.po.PostMediaPO;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO;
import edu.scnu.campuswall.infrastructure.dao.po.MediaPO;
import edu.scnu.campuswall.infrastructure.dao.po.PostCategoryPO;
import edu.scnu.campuswall.infrastructure.dao.po.PostFavoritePO;
import java.util.List;
import java.util.ArrayList;
import java.util.Objects;
import java.util.Optional;

@Repository
public class MysqlPostRepository implements IPostRepository {
    private static final String POST_SEARCH_SYNC_TASK_TYPE = "post_search_sync";

    private final IProfileDao userIds;
    private final IMediaDao mediaIds;
    private final IPostDao posts;
    private final ITaskDao searchTasks;

    public MysqlPostRepository(IProfileDao userIds, IMediaDao mediaIds, IPostDao posts, ITaskDao searchTasks) {
        this.userIds = userIds;
        this.mediaIds = mediaIds;
        this.posts = posts;
        this.searchTasks = searchTasks;
    }

    @Override
    @Transactional
    public PostAggregate insert(PostAggregate post) {
        PostPO row = new PostPO();
        row.setId(post.id());
        row.setAuthorId(java.util.Objects.requireNonNull(userIds.getUserIdByCode(post.authorId())));
        String categoryId = posts.getCategoryIdByCode(post.category().code());
        if (categoryId == null) throw BusinessException.missing("分类不存在");
        row.setCategoryId(categoryId);
        row.setContent(post.content());
        row.setContactType(post.contactType());
        row.setContactAccount(post.contactAccount());
        row.setPinned(post.pinned());
        row.setPinOrder(post.pinOrder());
        posts.insertPost(row);
        for (int i = 0; i < post.images().size(); i++) {
            PostMediaPO relation = new PostMediaPO();
            relation.setPostId(post.id());
            relation.setPositionNo(i + 1);
            relation.setMediaId(java.util.Objects.requireNonNull(mediaIds.getReadyMediaIdByCode(post.images().get(i))));
            posts.insertPostMedia(relation);
        }
        searchTasks.insertTask(POST_SEARCH_SYNC_TASK_TYPE, post.id());
        return find(post.id()).orElseThrow();
    }

    @Override
    public PageVO<PostAggregate> list(CategoryVO category, String author, int page, int size, PagePositionVO cursor) {
        String code = category == null ? null : category.code();
        return page(code, author, false, page, size, cursor);
    }

    @Override
    public PageVO<PostAggregate> hot(int page, int size) {
        PageVO<PostAggregate> result = page(null, null, true, page, size, null);
        return new PageVO<>(result.items(), result.hasMore());
    }

    private PageVO<PostAggregate> page(String category, String author, boolean hot, int page, int size, PagePositionVO cursor) {
        List<PostPO> rows = posts.listPosts(category, author, hot, size + 1, Pagination.offset(page, size), cursor);
        boolean more = rows.size() > size;
        List<PostAggregate> items = assemble(rows.subList(0, Math.min(size, rows.size())));
        PostAggregate last = items.isEmpty() ? null : items.get(items.size() - 1);
        return new PageVO<>(items, more, more ? new PagePositionVO(last.pinned() ? 1 : 0,
                last.pinOrder(), last.createdAt(), last.id()) : null);
    }

    @Override
    public List<PostAggregate> listVisible(List<String> ids, CategoryVO category, String author) {
        if (ids.isEmpty()) return List.of();
        return assemble(posts.listVisiblePostsByIds(ids, category == null ? null : category.code(), author));
    }

    @Override
    public PageVO<PostAggregate> favorites(String user, int page, int size, PagePositionVO cursor) {
        long offset = Pagination.offset(page, size);
        List<PostFavoritePO> rows = posts.listFavoritePostsByUserId(
                Objects.requireNonNull(userIds.getUserIdByCode(user)), size + 1, offset, cursor);
        List<PostFavoritePO> selected = rows.subList(0, Math.min(size, rows.size()));
        if (selected.isEmpty()) return new PageVO<>(List.of(), false);
        List<PostAggregate> hydrated = assemble(posts.listVisiblePostsByIds(
                selected.stream().map(PostFavoritePO::getPostId).toList(), null, null));
        Map<String, PostAggregate> byId = new HashMap<String, PostAggregate>();
        for (PostAggregate post : hydrated) byId.put(post.id(), post);
        List<PostAggregate> items = selected.stream().map((PostFavoritePO row) -> byId.get(row.getPostId()))
                .filter(Objects::nonNull).toList();
        boolean more = rows.size() > size;
        PostFavoritePO last = selected.get(selected.size() - 1);
        return new PageVO<>(items, more, more ? new PagePositionVO(0, 0, last.getCreateTime(), last.getId()) : null);
    }

    @Override
    public Optional<PostAggregate> find(String id) {
        return find(id, false);
    }

    @Override
    public Optional<PostAggregate> lock(String id) { return find(id, true); }

    private Optional<PostAggregate> find(String id, boolean lock) {
        PostPO row = posts.getPostById(id, lock);
        return row == null ? Optional.empty() : assemble(List.of(row)).stream().findFirst();
    }

    private List<PostAggregate> assemble(List<PostPO> rows) {
        if (rows.isEmpty()) return List.of();
        Map<String, String> authors = new HashMap<String, String>();
        for (CampusUserPO user : userIds.listUsersByIds(rows.stream().map(PostPO::getAuthorId).distinct().toList())) {
            authors.put(user.getId(), user.getUserCode());
        }
        Map<String, CategoryVO> categories = new HashMap<String, CategoryVO>();
        for (PostCategoryPO category : posts.listCategoriesByIds(rows.stream().map(PostPO::getCategoryId).distinct().toList())) {
            categories.put(category.getId(), new CategoryVO(category.getCode(), category.getLabel(), category.getPublishable()));
        }
        List<PostPO> validRows = rows.stream().filter((PostPO row) ->
                authors.containsKey(row.getAuthorId()) && categories.containsKey(row.getCategoryId())).toList();
        if (validRows.isEmpty()) return List.of();
        List<PostMediaPO> relations = posts.listPostMediaByPostIds(validRows.stream().map(PostPO::getId).toList());
        Map<String, String> media = new HashMap<String, String>();
        if (!relations.isEmpty()) {
            for (MediaPO row : mediaIds.listMediaByIds(relations.stream().map(PostMediaPO::getMediaId).distinct().toList())) {
                media.put(row.getId(), row.getMediaCode());
            }
        }
        Map<String, List<String>> images = new HashMap<String, List<String>>();
        for (PostMediaPO relation : relations) {
            String code = media.get(relation.getMediaId());
            if (code != null) images.computeIfAbsent(relation.getPostId(), (String ignored) -> new ArrayList<String>()).add(code);
        }
        return validRows.stream().map((PostPO row) -> new PostAggregate(row.getId(), authors.get(row.getAuthorId()),
                categories.get(row.getCategoryId()), row.getContent(), images.getOrDefault(row.getId(), List.of()),
                Objects.requireNonNullElse(row.getContactType(), ""), Objects.requireNonNullElse(row.getContactAccount(), ""),
                row.getPinned(), row.getPinOrder(), row.getCreateTime(), row.getViewCount(), Boolean.TRUE.equals(row.getDeleted()))).toList();
    }

    @Override
    @Transactional
    public Optional<PostAggregate> view(String id) {
        return find(id, true).map((PostAggregate current) -> {
            if (current.removed()) return current;
            PostAggregate next = current.viewed();
            posts.updatePostViewCount(id, next.views());
            return next;
        });
    }

    @Override
    @Transactional
    public Optional<PostAggregate> remove(String id, String user) {
        return find(id, true).map((PostAggregate current) -> {
            PostAggregate next = current.remove(user);
            if (!current.removed()) {
                posts.updatePostDeleted(id);
                searchTasks.insertTask(POST_SEARCH_SYNC_TASK_TYPE, id);
            }
            return next;
        });
    }
}
