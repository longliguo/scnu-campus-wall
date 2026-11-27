package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.domain.community.model.CommunityException;
import edu.scnu.campuswall.domain.post.adapter.port.IPostSearchPort;
import java.util.function.Function;
import java.util.stream.Collectors;
import edu.scnu.campuswall.domain.community.model.PageVO;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;
import edu.scnu.campuswall.infrastructure.dao.CampusIds;
import edu.scnu.campuswall.infrastructure.dao.IPostDao;
import edu.scnu.campuswall.infrastructure.dao.ITaskDao;
import edu.scnu.campuswall.domain.task.model.valobj.TaskTypeEnumVO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Duration;
import edu.scnu.campuswall.types.exception.SearchUnavailableException;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchHitEntity;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

@Repository
@Profile("local")
public class MysqlPostRepository implements IPostRepository {
    private static final int MAX_SEARCH_BATCHES = 10;
    private static final long SEARCH_BUDGET_NANOS = Duration.ofSeconds(3).toNanos();
    private final CampusIds db;
    private final IPostDao posts;
    private final ITaskDao searchTasks;
    private final IPostSearchPort search;

    public MysqlPostRepository(CampusIds db, IPostDao posts, ITaskDao searchTasks, IPostSearchPort search) {
        this.db = db;
        this.posts = posts;
        this.searchTasks = searchTasks;
        this.search = search;
    }

    @Override
    @Transactional
    public PostAggregate insert(PostAggregate post) {
        posts.insert(post.id(), db.userId(post.authorId()), posts.categoryId(post.category().code()), post.content(),
                post.contactType(), post.contactAccount(), post.pinned(), post.pinOrder());
        for (int i = 0; i < post.images().size(); i++) {
            posts.insertMedia(post.id(), i + 1, db.mediaId(post.images().get(i)));
        }
        searchTasks.insert(TaskTypeEnumVO.POST_SEARCH_SYNC.code(), post.id());
        return find(post.id()).orElseThrow();
    }

    @Override
    public PageVO<PostAggregate> list(CategoryEnumVO category, String keyword, String author, int page, int size, PageCursor cursor) {
        String code = category == null ? null : category.code();
        if (keyword != null && !keyword.isEmpty()) {
            return searchPage(code, keyword, author, page, size, cursor);
        }
        return page(code, author, false, page, size, cursor);
    }

    @Override
    public PageVO<PostAggregate> hot(int page, int size) {
        PageVO<PostAggregate> result = page(null, null, true, page, size, null);
        return new PageVO<>(result.items(), result.hasMore());
    }

    private PageVO<PostAggregate> page(String category, String author, boolean hot, int page, int size, PageCursor cursor) {
        List<Map<String, Object>> rows = posts.page(category, author, hot, size + 1, PageVO.offset(page, size), cursor);
        return toPage(rows, size, false);
    }

    private PageVO<PostAggregate> searchPage(String category, String keyword, String author,
                                            int page, int size, PageCursor cursor) {
        long offset = PageVO.offset(page, size);
        if (cursor == null && offset + size + 1 > 10000) {
            throw CommunityException.invalid("深分页请使用上一页返回的游标");
        }
        ArrayList<Map<String, Object>> rows = new ArrayList<Map<String, Object>>(size + 1);
        PageCursor position = cursor;
        PageCursor next = null;
        long started = System.nanoTime();
        for (int batch = 0; rows.size() <= size; batch++) {
            if (batch >= MAX_SEARCH_BATCHES || System.nanoTime() - started >= SEARCH_BUDGET_NANOS) {
                throw new SearchUnavailableException("帖子搜索暂不可用，请稍后重试");
            }
            int limit = size + 1;
            List<PostSearchHitEntity> hits =
                    search.search(keyword, category, author, position == null ? offset : 0L, limit, position);
            if (hits.isEmpty()) {
                break;
            }
            List<String> ids = hits.stream().map(hit -> hit.id()).toList();
            Map<String, Map<String, Object>> current =
                    posts.findVisibleByIds(ids, category, author).stream().collect(Collectors.toMap(
                    row -> (String) row.get("id"), Function.identity(), (first, ignored) -> first));
            for (PostSearchHitEntity hit : hits) {
                Map<String, Object> row = current.get(hit.id());
                if (row != null) {
                    rows.add(row);
                    if (rows.size() == size) {
                        next = hit.cursor();
                    }
                    if (rows.size() > size) {
                        break;
                    }
                }
            }
            position = hits.get(hits.size() - 1).cursor();
            if (hits.size() < limit) {
                break;
            }
        }
        PageVO<PostAggregate> result = toPage(rows, size, false);
        return new PageVO<>(result.items(), result.hasMore(), result.hasMore() ? next.encode() : null);
    }

    @Override
    public PageVO<PostAggregate> favorites(String user, int page, int size, PageCursor cursor) {
        long offset = PageVO.offset(page, size);
        return toPage(posts.favorites(db.userId(user), size + 1, offset, cursor), size, true);
    }

    private PageVO<PostAggregate> toPage(List<Map<String, Object>> rows, int size, boolean favorite) {
        boolean more = rows.size() > size;
        List<PostAggregate> items = rows.subList(0, Math.min(size, rows.size())).stream().map(this::toPost).toList();
        if (items.isEmpty()) {
            return new PageVO<>(List.of(), false);
        }
        HashMap<String, List<String>> images = new HashMap<String, List<String>>();
        for (Map<String, Object> row : posts.media(items.stream().map(PostAggregate::id).toList())) {
            images.computeIfAbsent((String) row.get("post_id"), ignored -> new ArrayList<>())
                    .add(CampusIds.imageUrl((String) row.get("media_code")));
        }
        PostAggregate last = items.get(items.size() - 1);
        Map<String, Object> row = rows.get(items.size() - 1);
        PageCursor key = favorite ? new PageCursor(0, 0, ((Timestamp) row.get("favorite_time")).toInstant(),
                (String) row.get("favorite_id")) : new PageCursor(last.pinned() ? 1 : 0, last.pinOrder(), last.createdAt(), last.id());
        return new PageVO<>(items.stream().map(post -> withImages(post, images.getOrDefault(post.id(), List.of())))
                .toList(), more, more ? key.encode() : null);
    }

    @Override
    public Optional<PostAggregate> find(String id) {
        return find(id, false);
    }

    private Optional<PostAggregate> find(String id, boolean lock) {
        return Optional.ofNullable(posts.find(id, lock)).map(this::toPost).map(post -> withImages(post,
                posts.media(List.of(post.id())).stream()
                        .map(row -> CampusIds.imageUrl((String) row.get("media_code"))).toList()));
    }

    private PostAggregate toPost(Map<String, Object> row) {
        Object pinned = row.get("is_pinned");
        boolean isPinned = pinned instanceof Boolean value ? value : ((Number) pinned).intValue() != 0;
        return new PostAggregate((String) row.get("id"), (String) row.get("user_code"),
                CategoryEnumVO.of((String) row.get("code")), (String) row.get("content"), List.of(),
                (String) row.getOrDefault("contact_type", ""), (String) row.getOrDefault("contact_account", ""),
                isPinned, ((Number) row.get("pin_order")).longValue(), ((Timestamp) row.get("create_time")).toInstant(),
                ((Number) row.get("view_count")).longValue(), row.get("remove_time") != null);
    }

    private PostAggregate withImages(PostAggregate post, List<String> images) {
        return new PostAggregate(post.id(), post.authorId(), post.category(), post.content(), images,
                post.contactType(), post.contactAccount(), post.pinned(), post.pinOrder(), post.createdAt(), post.views(), post.removed());
    }

    @Override
    @Transactional
    public Optional<PostAggregate> update(String id, UnaryOperator<PostAggregate> change) {
        return find(id, true).map(current -> {
            PostAggregate next = change.apply(current);
            if (next.views() != current.views()) posts.updateViews(id, next.views());
            if (next.removed() && !current.removed()) {
                posts.remove(id);
                searchTasks.insert(TaskTypeEnumVO.POST_SEARCH_SYNC.code(), id);
            }
            return next;
        });
    }
}
