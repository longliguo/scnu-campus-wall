package edu.scnu.campuswall.infrastructure.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 用户反馈记录写入，不承担互动或举报数据访问。 */
@Mapper
public interface IFeedbackDao {
    int insertFeedback(@Param("userId") String userId, @Param("content") String content);
}
