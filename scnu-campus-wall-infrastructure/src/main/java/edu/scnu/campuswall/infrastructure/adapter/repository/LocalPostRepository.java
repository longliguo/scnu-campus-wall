package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.UnaryOperator;

@Repository
@Profile("local")
public class LocalPostRepository implements IPostRepository {
    private final ConcurrentHashMap<Long, PostAggregate> posts = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong();

    public LocalPostRepository() {
        save(new PostAggregate(nextId(), "campus", CategoryEnumVO.LIFE,
                "欢迎来到南海华师校园墙。分享校园生活、交换闲置，遇到问题也可以在这里求助。",
                List.of(), "", "", true, Instant.now(), 0, false));
    }

    @Override public long nextId() { return ids.incrementAndGet(); }
    @Override public void save(PostAggregate post) { posts.put(post.id(), post); }
    @Override public List<PostAggregate> findAll() { return List.copyOf(posts.values()); }
    @Override public Optional<PostAggregate> find(long id) { return Optional.ofNullable(posts.get(id)); }

    @Override
    public Optional<PostAggregate> update(long id, UnaryOperator<PostAggregate> change) {
        return Optional.ofNullable(posts.computeIfPresent(id, (key, post) -> change.apply(post)));
    }
}
