package edu.scnu.campuswall.infrastructure.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 举报记录及其证据媒体关系，不承担举报资格判断。 */
@Mapper
public interface IReportDao {
    int insertReport(@Param("id") String id, @Param("postId") String postId, @Param("userId") String userId,
               @Param("type") String type, @Param("reason") String reason);

    int insertReportMedia(@Param("reportId") String reportId, @Param("position") int position, @Param("mediaId") String mediaId);
    java.util.List<edu.scnu.campuswall.infrastructure.dao.po.ReportPO> listReportsForModeration(
            @Param("status") String status, @Param("limit") int limit,
            @Param("cursor") edu.scnu.campuswall.types.paging.PagePositionVO cursor);
    java.util.List<edu.scnu.campuswall.infrastructure.dao.po.ReportMediaPO> listReportMediaByReportIds(@Param("ids") java.util.List<String> ids);
    int updateReportProcessed(@Param("id") String id, @Param("admin") String admin,
            @Param("status") String status, @Param("reason") String reason);
    java.util.List<edu.scnu.campuswall.infrastructure.dao.po.ReportPO> listReportsForModerationPage(
            @Param("status") String status, @Param("limit") int limit,
            @Param("offset") long offset);
    long countReportsForModeration(@Param("status") String status);
}
