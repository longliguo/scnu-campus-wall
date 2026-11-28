package edu.scnu.campuswall.infrastructure.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 举报记录及其证据媒体关系，不承担举报资格判断。 */
@Mapper
public interface IReportDao {
    int insertReport(@Param("id") String id, @Param("postId") String postId, @Param("userId") String userId,
               @Param("type") String type, @Param("reason") String reason);

    int insertReportMedia(@Param("reportId") String reportId, @Param("position") int position, @Param("mediaId") String mediaId);
}
