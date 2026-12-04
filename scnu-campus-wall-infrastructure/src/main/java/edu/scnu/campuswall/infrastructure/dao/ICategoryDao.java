package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.infrastructure.dao.po.PostCategoryPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface ICategoryDao {
    List<PostCategoryPO> listCategories();
    int insertCategory(@Param("row") PostCategoryPO row);
    int updateCategory(@Param("id") String id, @Param("label") String label,
                       @Param("sortOrder") int sortOrder, @Param("publishable") boolean publishable);
}
