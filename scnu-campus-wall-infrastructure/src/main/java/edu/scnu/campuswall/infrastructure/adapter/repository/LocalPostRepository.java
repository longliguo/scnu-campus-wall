package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.domain.community.model.PageVO;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import java.util.Map;
import java.util.stream.Stream;

@Repository
@Profile("test-memory")
public class LocalPostRepository implements IPostRepository {
    private final ConcurrentHashMap<String, PostAggregate> posts = new ConcurrentHashMap<>();

    private final LocalInteractionRepository interactions;

    public LocalPostRepository(LocalInteractionRepository interactions) {
        this.interactions = interactions;
        insert(new PostAggregate(java.util.UUID.randomUUID().toString(), "campus", CategoryEnumVO.LIFE,
                "欢迎来到南海华师校园墙。分享校园生活、交换闲置，遇到问题也可以在这里求助。",
                List.of(), "", "", true, 0, Instant.now(), 0, false));
    }

    @Override public PostAggregate insert(PostAggregate post) {
        posts.put(post.id(), post);
        return post;
    }
    @Override
    public PageVO<PostAggregate> list(CategoryEnumVO category, String keyword, String author, int page, int size, PageCursor cursor) {
        return PageVO.seek(posts.values().stream().filter(post -> !post.removed())
                .filter(post -> category == null || category == post.category())
                .filter(post -> author == null || author.equals(post.authorId()))
                .filter(post -> post.content().toLowerCase(Locale.ROOT).contains(keyword)),
                cursor, page, size, post -> new PageCursor(post.pinned() ? 1 : 0,
                        post.pinOrder(), post.createdAt(), post.id()));
    }

    @Override
    public PageVO<PostAggregate> hot(int page, int size) {
        return PageVO.slice(posts.values().stream().filter(post -> !post.removed())
                .sorted(Comparator.comparingLong(PostAggregate::views).reversed()
                        .thenComparing(PostAggregate::createdAt, Comparator.reverseOrder())
                        .thenComparing(Comparator.comparing(PostAggregate::id).reversed()))
                .toList(), page, size);
    }
    @Override
    public PageVO<PostAggregate> favorites(String user, int page, int size, PageCursor cursor) {
        Map<String, PageCursor> keys = interactions.favoritePosts(user);
        Stream<PostAggregate> items = keys.keySet().stream().map(this::find).flatMap(Optional::stream)
                .filter(post -> !post.removed());
        return PageVO.seek(items, cursor, page, size, post -> keys.get(post.id()));
    }

    @Override public Optional<PostAggregate> find(String id) { return Optional.ofNullable(posts.get(id)); }

    @Override
    public Optional<PostAggregate> update(String id, UnaryOperator<PostAggregate> change) {
        return Optional.ofNullable(posts.computeIfPresent(id, (key, post) -> change.apply(post)));
    }
}
