package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.domain.community.model.PageVO;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;
import edu.scnu.campuswall.infrastructure.dao.CampusIds;
import edu.scnu.campuswall.infrastructure.dao.IPostDao;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

@Repository
@Profile("local")
public class MysqlPostRepository implements IPostRepository {
    private final CampusIds db;
    private final IPostDao posts;

    public MysqlPostRepository(CampusIds db, IPostDao posts) {
        this.db = db;
        this.posts = posts;
    }

    @Override
    @Transactional
    public PostAggregate insert(PostAggregate post) {
        posts.insert(post.id(), db.userId(post.authorId()), posts.categoryId(post.category().code()), post.content(),
                post.contactType(), post.contactAccount(), post.pinned(), post.pinOrder());
        for (int i = 0; i < post.images().size(); i++) {
            posts.insertMedia(post.id(), i + 1, db.mediaId(post.images().get(i)));
        }
        return find(post.id()).orElseThrow();
    }

    @Override
    public PageVO<PostAggregate> list(CategoryEnumVO category, String keyword, String author, int page, int size, PageCursor cursor) {
        return page(category == null ? null : category.code(), keyword, author, false, page, size, cursor);
    }

    @Override
    public PageVO<PostAggregate> hot(int page, int size) {
        var result = page(null, null, null, true, page, size, null);
        return new PageVO<>(result.items(), result.hasMore());
    }

    private PageVO<PostAggregate> page(String category, String keyword, String author, boolean hot, int page, int size, PageCursor cursor) {
        String searchPhrase = keyword == null || keyword.isEmpty() ? null : '"' + keyword.replace('"', ' ') + '"';
        var rows = posts.page(category, searchPhrase, author, hot, size + 1, PageVO.offset(page, size), cursor);
        return toPage(rows, size, false);
    }

    @Override
    public PageVO<PostAggregate> favorites(String user, int page, int size, PageCursor cursor) {
        long offset = PageVO.offset(page, size);
        return toPage(posts.favorites(db.userId(user), size + 1, offset, cursor), size, true);
    }

    private PageVO<PostAggregate> toPage(List<Map<String, Object>> rows, int size, boolean favorite) {
        boolean more = rows.size() > size;
        var items = rows.subList(0, Math.min(size, rows.size())).stream().map(this::toPost).toList();
        if (items.isEmpty()) {
            return new PageVO<>(List.of(), false);
        }
        var images = new HashMap<String, List<String>>();
        for (var row : posts.media(items.stream().map(PostAggregate::id).toList())) {
            images.computeIfAbsent((String) row.get("post_id"), ignored -> new ArrayList<>())
                    .add(CampusIds.imageUrl((String) row.get("media_code")));
        }
        var last = items.get(items.size() - 1);
        var row = rows.get(items.size() - 1);
        var key = favorite ? new PageCursor(0, 0, ((Timestamp) row.get("favorite_time")).toInstant(),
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
            var next = change.apply(current);
            if (next.views() != current.views()) posts.updateViews(id, next.views());
            if (next.removed() && !current.removed()) posts.remove(id);
            return next;
        });
    }
}
