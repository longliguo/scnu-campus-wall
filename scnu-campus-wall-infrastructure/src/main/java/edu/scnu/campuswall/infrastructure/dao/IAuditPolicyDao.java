package edu.scnu.campuswall.infrastructure.dao;
import edu.scnu.campuswall.infrastructure.dao.po.*;
import org.apache.ibatis.annotations.*;
import java.time.Instant;
import java.util.List;
@Mapper
public interface IAuditPolicyDao {
 AuditSettingsPO getAuditSettings();
 int updateAuditSettings(@Param("aliyunEnabled") boolean aliyunEnabled, @Param("bailianEnabled") boolean bailianEnabled);
 List<AuditPhrasePO> listEnabledPhrases();
 List<AuditTemplatePO> listEnabledTemplates();
 AuditConclusionPO getValidConclusion(@Param("scene") String scene, @Param("hash") String hash,
  @Param("version") int version, @Param("now") Instant now);
 int insertConclusion(@Param("row") AuditConclusionPO row);
}
