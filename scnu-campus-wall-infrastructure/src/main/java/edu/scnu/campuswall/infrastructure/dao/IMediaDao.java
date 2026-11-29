package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.infrastructure.dao.po.MediaPO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 媒体元数据、状态及 ready 媒体标识查询。 */
@Mapper
public interface IMediaDao {

    String getReadyMediaIdByCode(@Param("code") String code);
    int insertMedia(@Param("row") MediaPO row);
    int updateMediaStatus(@Param("id") String id, @Param("status") String status);
    MediaPO getReadyMediaByCode(@Param("code") String code);
    String getReadyMediaOwnerByCode(@Param("code") String code);
    List<MediaPO> listMediaByIds(@Param("ids") List<String> ids);
}
