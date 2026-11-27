package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.infrastructure.dao.po.PostSearchDocumentPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/** 帖子搜索文档读取，不维护通用任务状态。 */
@Mapper
public interface IPostSearchDao {
    List<PostSearchDocumentPO> documents(@Param("postIds") List<String> postIds);
    List<PostSearchDocumentPO> scan(@Param("afterId") String afterId, @Param("upperId") String upperId, @Param("limit") int limit);
    String upperBound();
}
