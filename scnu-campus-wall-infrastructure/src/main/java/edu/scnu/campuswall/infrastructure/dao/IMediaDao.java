package edu.scnu.campuswall.infrastructure.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.Map;

@Mapper
public interface IMediaDao {
    int insert(@Param("id") String id, @Param("code") String code, @Param("owner") String owner,
               @Param("bucket") String bucket, @Param("key") byte[] key, @Param("type") String type, @Param("size") int size);
    int updateStatus(@Param("id") String id, @Param("status") String status);
    Map<String, Object> find(@Param("code") String code);
    String findOwner(@Param("code") String code);
}
