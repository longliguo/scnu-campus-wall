package edu.scnu.campuswall.domain.post.adapter.repository;

import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;

import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.domain.community.model.PageVO;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;

import java.util.Optional;
import java.util.function.UnaryOperator;

public interface IPostRepository {
    PostAggregate insert(PostAggregate post);
    PageVO<PostAggregate> list(CategoryEnumVO category, String keyword, String author, int page, int size, PageCursor cursor);
    PageVO<PostAggregate> hot(int page, int size);
    PageVO<PostAggregate> favorites(String user, int page, int size, PageCursor cursor);
    Optional<PostAggregate> find(String id);
    Optional<PostAggregate> update(String id, UnaryOperator<PostAggregate> change);
}
