package edu.scnu.campuswall.infrastructure.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ICommonDao {
    String userId(@Param("code") String code);
    String mediaId(@Param("code") String code);
}
