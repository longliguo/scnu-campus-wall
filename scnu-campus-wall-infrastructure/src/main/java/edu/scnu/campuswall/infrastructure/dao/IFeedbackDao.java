package edu.scnu.campuswall.infrastructure.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import edu.scnu.campuswall.infrastructure.dao.po.FeedbackPO;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import java.util.List;

/** 用户反馈记录写入，不承担互动或举报数据访问。 */
@Mapper
public interface IFeedbackDao {
    int insertFeedback(@Param("userId") String userId, @Param("content") String content);
    List<FeedbackPO> listFeedbackForModeration(@Param("status") String status, @Param("limit") int limit,
                                             @Param("cursor") PagePositionVO cursor);
    int updateFeedbackProcessed(@Param("id") String id, @Param("admin") String admin, @Param("remark") String remark);
    List<FeedbackPO> listFeedbackForModerationPage(@Param("status") String status, @Param("limit") int limit,
                                             @Param("offset") long offset);
    long countFeedbackForModeration(@Param("status") String status);
}
