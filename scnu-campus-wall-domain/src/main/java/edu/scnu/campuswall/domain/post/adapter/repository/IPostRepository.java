package edu.scnu.campuswall.domain.post.adapter.repository;

import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;

import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;

public interface IPostRepository {
    long nextId();
    void save(PostAggregate post);
    List<PostAggregate> findAll();
    Optional<PostAggregate> find(long id);
    Optional<PostAggregate> update(long id, UnaryOperator<PostAggregate> change);
}
