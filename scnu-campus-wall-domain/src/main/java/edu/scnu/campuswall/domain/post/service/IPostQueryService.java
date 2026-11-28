package edu.scnu.campuswall.domain.post.service;

import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;

/** 帖子查询，负责协调搜索命中与本系统的当前可见数据。 */
public interface IPostQueryService {
    PageVO<PostAggregate> list(CategoryEnumVO category, String keyword, String author,
                               int page, int size, PagePositionVO cursor);
}
