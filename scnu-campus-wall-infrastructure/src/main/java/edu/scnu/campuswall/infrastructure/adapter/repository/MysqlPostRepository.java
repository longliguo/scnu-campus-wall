package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.types.paging.Pagination;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;
import edu.scnu.campuswall.infrastructure.dao.CampusIds;
import edu.scnu.campuswall.infrastructure.dao.IPostDao;
import edu.scnu.campuswall.infrastructure.dao.ITaskDao;
import edu.scnu.campuswall.infrastructure.dao.po.TaskTypeEnum;
import edu.scnu.campuswall.infrastructure.dao.po.PostMediaPO;
import edu.scnu.campuswall.infrastructure.dao.po.PostPO;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Objects;
import java.util.Optional;

@Repository
public class MysqlPostRepository implements IPostRepository {
    private final CampusIds db;
    private final IPostDao posts;
    private final ITaskDao searchTasks;

    public MysqlPostRepository(CampusIds db, IPostDao posts, ITaskDao searchTasks) {
        this.db = db;
        this.posts = posts;
        this.searchTasks = searchTasks;
    }

    @Override
    @Transactional
    public PostAggregate insert(PostAggregate post) {
        posts.insertPost(post.id(), db.userId(post.authorId()), posts.getCategoryIdByCode(post.category().code()), post.content(),
                post.contactType(), post.contactAccount(), post.pinned(), post.pinOrder());
        for (int i = 0; i < post.images().size(); i++) {
            posts.insertPostMedia(post.id(), i + 1, db.mediaId(post.images().get(i)));
        }
        searchTasks.insertTask(TaskTypeEnum.POST_SEARCH_SYNC.code(), post.id());
        return find(post.id()).orElseThrow();
    }

    @Override
    public PageVO<PostAggregate> list(CategoryEnumVO category, String author, int page, int size, PagePositionVO cursor) {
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
        return toPage(rows, size, false);
    }

    @Override
    public List<PostAggregate> listVisible(List<String> ids, CategoryEnumVO category, String author) {
        if (ids.isEmpty()) return List.of();
        List<PostAggregate> items = posts.listVisiblePostsByIds(ids, category == null ? null : category.code(), author)
                .stream().map(this::toPost).toList();
        return withMedia(items);
    }

    private List<PostAggregate> withMedia(List<PostAggregate> items) {
        if (items.isEmpty()) return List.of();
        HashMap<String, List<String>> images = new HashMap<String, List<String>>();
        for (PostMediaPO row : posts.listPostMediaByPostIds(items.stream().map(PostAggregate::id).toList())) {
            images.computeIfAbsent(row.getPostId(), (String ignored) -> new ArrayList<String>())
                    .add(row.getMediaCode());
        }
        return items.stream().map((PostAggregate post) -> withImages(post, images.getOrDefault(post.id(), List.of())))
                .toList();
    }

    @Override
    public PageVO<PostAggregate> favorites(String user, int page, int size, PagePositionVO cursor) {
        long offset = Pagination.offset(page, size);
        return toPage(posts.listFavoritePostsByUserId(db.userId(user), size + 1, offset, cursor), size, true);
    }

    private PageVO<PostAggregate> toPage(List<PostPO> rows, int size, boolean favorite) {
        boolean more = rows.size() > size;
        List<PostAggregate> items = rows.subList(0, Math.min(size, rows.size())).stream().map(this::toPost).toList();
        if (items.isEmpty()) {
            return new PageVO<>(List.of(), false);
        }
        PostAggregate last = items.get(items.size() - 1);
        PostPO row = rows.get(items.size() - 1);
        PagePositionVO key = favorite ? new PagePositionVO(0, 0, row.getFavoriteTime(),
                row.getFavoriteId()) : new PagePositionVO(last.pinned() ? 1 : 0, last.pinOrder(), last.createdAt(), last.id());
        return new PageVO<>(withMedia(items), more, more ? key : null);
    }

    @Override
    public Optional<PostAggregate> find(String id) {
        return find(id, false);
    }

    private Optional<PostAggregate> find(String id, boolean lock) {
        return Optional.ofNullable(posts.getPostById(id, lock)).map(this::toPost).map((PostAggregate post) -> withImages(post,
                posts.listPostMediaByPostIds(List.of(post.id())).stream()
                        .map(PostMediaPO::getMediaCode).toList()));
    }

    private PostAggregate toPost(PostPO row) {
        return new PostAggregate(row.getId(), row.getUserCode(), CategoryEnumVO.of(row.getCode()),
                row.getContent(), List.of(), Objects.requireNonNullElse(row.getContactType(), ""),
                Objects.requireNonNullElse(row.getContactAccount(), ""), row.getPinned(), row.getPinOrder(),
                row.getCreateTime(), row.getViewCount(), row.getRemoveTime() != null);
    }

    private PostAggregate withImages(PostAggregate post, List<String> images) {
        return new PostAggregate(post.id(), post.authorId(), post.category(), post.content(), images,
                post.contactType(), post.contactAccount(), post.pinned(), post.pinOrder(), post.createdAt(), post.views(), post.removed());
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
                posts.updatePostRemoveTime(id);
                searchTasks.insertTask(TaskTypeEnum.POST_SEARCH_SYNC.code(), id);
            }
            return next;
        });
    }
}
