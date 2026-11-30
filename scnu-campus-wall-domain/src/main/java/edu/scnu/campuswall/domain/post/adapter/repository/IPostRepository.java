package edu.scnu.campuswall.domain.post.adapter.repository;

import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;

import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;

import java.util.Optional;
import java.util.List;

public interface IPostRepository {
    PostAggregate insert(PostAggregate post);
    PageVO<PostAggregate> list(CategoryEnumVO category, String author, int page, int size, PagePositionVO cursor);
    PageVO<PostAggregate> hot(int page, int size);
    PageVO<PostAggregate> favorites(String user, int page, int size, PagePositionVO cursor);
    Optional<PostAggregate> find(String id);
    Optional<PostAggregate> lock(String id);
    List<PostAggregate> listVisible(List<String> ids, CategoryEnumVO category, String author);
    Optional<PostAggregate> view(String id);
    Optional<PostAggregate> remove(String id, String user);
}
