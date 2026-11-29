package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.infrastructure.dao.po.PostPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/** 搜索文档投影读取，不维护任务或调用搜索引擎。 */
@Mapper
public interface IPostSearchDocumentDao {
    List<PostPO> listDocumentsByPostIds(@Param("postIds") List<String> postIds);
}
