package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;
import edu.scnu.campuswall.infrastructure.dao.CampusJdbc;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import edu.scnu.campuswall.domain.community.model.PageVO;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;

@Repository
@Profile("local")
public class MysqlPostRepository implements IPostRepository {
    private static final String POST = """
            SELECT p.*, u.user_code, c.code
            FROM post p JOIN campus_user u ON u.id = p.author_id JOIN post_category c ON c.id = p.category_id
            """;
    private final CampusJdbc db;

    public MysqlPostRepository(CampusJdbc db) {
        this.db = db;
    }

    @Override
    @Transactional
    public PostAggregate insert(PostAggregate post) {
        String category = db.sql("SELECT id FROM post_category WHERE code = ?", post.category().code())
                .query(String.class).single();
        String id = post.id();
        db.sql("""
                INSERT INTO post (id, author_id, category_id, content, contact_type, contact_account, is_pinned, pin_order)
                VALUES (?, ?, ?, ?, NULLIF(?, ''), NULLIF(?, ''), ?, ?)
                """, id, db.userId(post.authorId()), category, post.content(), post.contactType(), post.contactAccount(),
                post.pinned(), post.pinOrder()).update();
        for (int i = 0; i < post.images().size(); i++) {
            db.sql("INSERT INTO post_media (post_id, position_no, media_id) VALUES (?, ?, ?)",
                    id, i + 1, db.mediaId(post.images().get(i))).update();
        }
        return find(id).orElseThrow();
    }

    @Override
    public PageVO<PostAggregate> list(CategoryEnumVO category, String keyword, String author, int page, int size) {
        var where = new StringBuilder(" WHERE p.remove_time IS NULL");
        var args = new ArrayList<>();
        if (category != null) {
            where.append(" AND p.category_id = (SELECT id FROM post_category WHERE code = ?)");
            args.add(category.code());
        }
        if (author != null) {
            where.append(" AND p.author_id = (SELECT id FROM campus_user WHERE user_code = ?)");
            args.add(author);
        }
        if (!keyword.isEmpty()) {
            where.append(" AND LOCATE(CAST(? AS BINARY), CAST(LOWER(p.content) AS BINARY)) > 0");
            args.add(keyword);
        }
        return page(where + " ORDER BY p.is_pinned DESC, p.pin_order DESC, p.create_time DESC, p.id DESC", args, page, size);
    }

    @Override
    public PageVO<PostAggregate> hot(int page, int size) {
        return page(" WHERE p.remove_time IS NULL ORDER BY p.view_count DESC, p.create_time DESC, p.id DESC",
                new ArrayList<>(), page, size);
    }

    private PageVO<PostAggregate> page(String query, List<Object> args, int page, int size) {
        long offset = PageVO.offset(page, size);
        args.add(size + 1);
        args.add(offset);
        int orderStart = query.indexOf(" ORDER BY ");
        String order = query.substring(orderStart);
        String ids = "SELECT p.id FROM post p" + query + " LIMIT ? OFFSET ?";
        var result = readSql(POST + " JOIN (" + ids + ") page_ids ON p.id = page_ids.id" + order, args.toArray());
        boolean more = result.size() > size;
        var items = result.subList(0, Math.min(size, result.size()));
        if (items.isEmpty()) return new PageVO<>(List.of(), false);
        var images = new HashMap<String, List<String>>();
        String placeholders = String.join(", ", Collections.nCopies(items.size(), "?"));
        db.sql("""
                SELECT a.post_id, m.media_code FROM post_media a JOIN media_object m ON m.id = a.media_id
                WHERE a.post_id IN (%s) ORDER BY a.post_id, a.position_no
                """.formatted(placeholders), items.stream().map(PostAggregate::id).toArray())
                .query((rs, row) -> {
                    images.computeIfAbsent(rs.getString("post_id"), ignored -> new ArrayList<>())
                            .add(CampusJdbc.imageUrl(rs.getString("media_code")));
                    return row;
                }).list();
        return new PageVO<>(items.stream().map(post -> withImages(post, images.getOrDefault(post.id(), List.of())))
                .toList(), more);
    }

    @Override
    public Optional<PostAggregate> find(String id) {
        return find(id, false);
    }

    private Optional<PostAggregate> find(String id, boolean lock) {
        return read(" WHERE p.id = ?" + (lock ? " FOR UPDATE OF p" : ""), id)
                .stream().findFirst().map(this::withImages);
    }

    private List<PostAggregate> read(String where, Object... args) {
        return readSql(POST + where, args);
    }

    private List<PostAggregate> readSql(String sql, Object... args) {
        return db.sql(sql, args).query((rs, row) -> new PostAggregate(
                rs.getString("id"), rs.getString("user_code"), CategoryEnumVO.of(rs.getString("code")),
                rs.getString("content"), List.of(), Optional.ofNullable(rs.getString("contact_type")).orElse(""),
                Optional.ofNullable(rs.getString("contact_account")).orElse(""), rs.getBoolean("is_pinned"), rs.getLong("pin_order"),
                rs.getTimestamp("create_time").toInstant(), rs.getLong("view_count"),
                rs.getTimestamp("remove_time") != null)).list();
    }

    private PostAggregate withImages(PostAggregate post) {
        var images = db.sql("""
                SELECT m.media_code FROM post_media a JOIN media_object m ON m.id = a.media_id
                WHERE a.post_id = ? ORDER BY a.position_no
                """, post.id()).query(String.class).list().stream().map(CampusJdbc::imageUrl).toList();
        return withImages(post, images);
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
            if (next.views() != current.views()) {
                db.sql("UPDATE post SET view_count = ? WHERE id = ?", next.views(), id).update();
            }
            if (next.removed() && !current.removed()) {
                db.sql("UPDATE post SET remove_time = UTC_TIMESTAMP(6) WHERE id = ?", id).update();
            }
            return next;
        });
    }
}
