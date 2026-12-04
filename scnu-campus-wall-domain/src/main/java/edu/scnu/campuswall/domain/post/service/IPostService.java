package edu.scnu.campuswall.domain.post.service;

import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import java.util.List;
import java.util.Optional;

/** Post 领域能力契约。 */
public interface IPostService {
    PostAggregate submit(PostAggregate post);
    PostAggregate publish(String user, String category, String body, List<String> images,
                                 String contactType, String contactAccount);
    PageVO<PostAggregate> list(String category, String keyword, String author, int page, int size, PagePositionVO cursor);
    PageVO<PostAggregate> hot(int page, int size);
    PostAggregate get(String id);
    /** 在调用方事务内锁定有效帖子，写入与删除均须遵循用户、帖子的加锁顺序。 */
    PostAggregate lock(String id);
    PageVO<PostAggregate> favorites(String user, int page, int size, PagePositionVO cursor);
    List<PostAggregate> findMany(List<String> ids);
    Optional<PostAggregate> find(String id);
    PostAggregate view(String id);
    void remove(String id, String user);
}
