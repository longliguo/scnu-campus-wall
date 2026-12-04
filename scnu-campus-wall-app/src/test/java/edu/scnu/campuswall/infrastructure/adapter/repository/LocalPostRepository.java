package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.types.paging.Pagination;
import edu.scnu.campuswall.test.support.MemoryPagination;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryVO;

import java.time.Instant;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.stream.Stream;

public class LocalPostRepository implements IPostRepository {
    private final ConcurrentHashMap<String, PostAggregate> posts = new ConcurrentHashMap<>();

    private final LocalInteractionRepository interactions;
    private java.util.function.Predicate<String> visible = (String id) -> true;
    public void setVisibility(java.util.function.Predicate<String> visible) { this.visible = visible; }

    public LocalPostRepository(LocalInteractionRepository interactions) {
        this.interactions = interactions;
        insert(new PostAggregate(java.util.UUID.randomUUID().toString(), "campus", new CategoryVO("life", "分享生活", true),
                "欢迎来到南海华师校园墙。分享校园生活、交换闲置，遇到问题也可以在这里求助。",
                List.of(), "", "", true, 0, Instant.now(), 0, false));
    }

    @Override public PostAggregate insert(PostAggregate post) {
        posts.put(post.id(), post);
        return post;
    }
    @Override
    public PageVO<PostAggregate> list(CategoryVO category, String author, int page, int size, PagePositionVO cursor) {
        return MemoryPagination.seek(matching(category, "", author), cursor, page, size,
                (PostAggregate post) -> new PagePositionVO(post.pinned() ? 1 : 0,
                        post.pinOrder(), post.createdAt(), post.id()));
    }

    public Stream<PostAggregate> matching(CategoryVO category, String keyword, String author) {
        return posts.values().stream().filter((PostAggregate post) -> !post.removed() && visible.test(post.id()))
                .filter((PostAggregate post) -> category == null || category.code().equals(post.category().code()))
                .filter((PostAggregate post) -> author == null || author.equals(post.authorId()))
                .filter((PostAggregate post) -> post.content().toLowerCase(Locale.ROOT).contains(keyword));
    }

    @Override
    public PageVO<PostAggregate> hot(int page, int size) {
        return MemoryPagination.slice(posts.values().stream().filter((PostAggregate post) -> !post.removed() && visible.test(post.id()))
                .sorted(Comparator.comparingLong(PostAggregate::views).reversed()
                        .thenComparing(PostAggregate::createdAt, Comparator.reverseOrder())
                        .thenComparing(Comparator.comparing(PostAggregate::id).reversed()))
                .toList(), page, size);
    }
    @Override
    public PageVO<PostAggregate> favorites(String user, int page, int size, PagePositionVO cursor) {
        Map<String, PagePositionVO> keys = interactions.favoritePosts(user);
        Stream<PostAggregate> items = keys.keySet().stream().map(this::find).flatMap(Optional::stream)
                .filter((PostAggregate post) -> !post.removed() && visible.test(post.id()));
        return MemoryPagination.seek(items, cursor, page, size, (PostAggregate post) -> keys.get(post.id()));
    }

    @Override public Optional<PostAggregate> find(String id) { return Optional.ofNullable(posts.get(id)); }

    @Override
    public List<PostAggregate> listVisible(List<String> ids, CategoryVO category, String author) {
        return ids.stream().map(posts::get).filter(java.util.Objects::nonNull)
                .filter((PostAggregate post) -> !post.removed() && visible.test(post.id()))
                .filter((PostAggregate post) -> category == null || category.code().equals(post.category().code()))
                .filter((PostAggregate post) -> author == null || author.equals(post.authorId())).toList();
    }

    @Override
    public Optional<PostAggregate> view(String id) {
        return Optional.ofNullable(posts.computeIfPresent(id,
                (String key, PostAggregate post) -> post.removed() ? post : post.viewed()));
    }

    @Override
    public Optional<PostAggregate> remove(String id, String user) {
        return Optional.ofNullable(posts.computeIfPresent(id,
                (String key, PostAggregate post) -> post.remove(user)));
    }
    @Override
    public Optional<PostAggregate> lock(String id) { return find(id); }
}
