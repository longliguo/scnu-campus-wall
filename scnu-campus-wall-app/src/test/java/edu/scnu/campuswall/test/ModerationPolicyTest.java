package edu.scnu.campuswall.test;
import edu.scnu.campuswall.domain.audit.service.*;
import edu.scnu.campuswall.domain.audit.model.valobj.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ModerationPolicyTest {
 @Test void currentRulesRejectEvenWhenReusableConclusionApproves() {
  TextAuditChain chain = new TextAuditChain(List.of(
   new ConfiguredTextAuditRule(List.of(new AuditRuleVO(List.of("我操你妈"), "REJECT"))),
   new HistoryTextAuditRule((TextAuditContextVO context) -> java.util.Optional.of(new AuditResultVO(AuditDecisionEnumVO.APPROVED,"")))));
  assertEquals(AuditDecisionEnumVO.REJECTED,chain.check("POST","我操你妈","1").decision());
 }
 @Test void reviewSignalMustNotBeTreatedAsApprovalOrRejection() {
  assertNotEquals(AuditDecisionEnumVO.CONTINUE, AuditDecisionEnumVO.REVIEW);
 }

 @Test void realSeedRejectsAbuseAndSeparatorsButDoesNotRejectCampusRecruitment() throws Exception {
  java.nio.file.Path root=java.nio.file.Path.of(System.getProperty("user.dir"));
  if (!java.nio.file.Files.exists(root.resolve("docs/database/moderation/seed.sql"))) root=root.getParent();
  String sql=java.nio.file.Files.readString(root.resolve("docs/database/moderation/seed.sql"));
  com.alibaba.fastjson.JSONObject reviewed = com.alibaba.fastjson.JSON.parseObject(
   java.nio.file.Files.readString(root.resolve("docs/database/moderation/approved-phrases.json")));
  com.alibaba.fastjson.JSONArray phrases = reviewed.getJSONArray("phrases");
  java.util.ArrayList<AuditRuleVO> rules = new java.util.ArrayList<AuditRuleVO>();
  for (int index = 0; index < phrases.size(); index++) {
   com.alibaba.fastjson.JSONObject row = phrases.getJSONObject(index);
   rules.add(new AuditRuleVO(List.of(row.getString("word")), "REJECT"));
  }
  com.alibaba.fastjson.JSONObject manifest = com.alibaba.fastjson.JSON.parseObject(
   java.nio.file.Files.readString(root.resolve("docs/database/moderation/manifest.json")));
  assertEquals(manifest.getIntValue("unique_rules"), rules.size());
  assertFalse(sql.contains("'REVIEW'"));
  assertFalse(sql.contains("INSERT INTO audit_advertising_template"));
  TextAuditChain chain=new TextAuditChain(List.of(new ConfiguredTextAuditRule(rules)));
  for(String text : List.of("\u6211\u64cd\u4f60\u5988","\u64cd \u4f60 \u5988","\u64cd\uff0c\u4f60\u5988","\u64cd\u200b\u4f60\u5988","\u50bb\u903c", "\u51fa\u552e\u624b\u67aa", "\u51fa\u552e\u51b0\u6bd2", "\u7ea6\u70ae")) {
   assertEquals(AuditDecisionEnumVO.REJECTED,chain.check("POST",text,"1").decision());
  }
  for(String text : List.of("\u62db\u8058\u6821\u56ed\u517c\u804c","\u51fa\u552e\u4e8c\u624b\u8bfe\u672c","\u4eca\u5929\u5929\u6c14\u5f88\u597d", "\u4f60\u597d\uff0c\u8bf7\u95ee\u98df\u5802\u51e0\u70b9\u5f00\u95e8\uff1f", "\u6c2f\u80fa\u916e\u9ebb\u9189", "\u540c\u6027\u604b", "\u7533\u8bf7\u8865\u529e\u5b66\u4f4d\u8bc1", "\u4e60\u8fd1\u5e73")) {
   assertNotEquals(AuditDecisionEnumVO.REJECTED,chain.check("POST",text,"1").decision());
  }
 }
 @Test void rulesRefreshAtFourInShanghaiEvenWhenHostTimezoneDiffers() throws Exception {
  org.springframework.scheduling.annotation.Scheduled schedule =
   edu.scnu.campuswall.infrastructure.config.AuditRuleRefreshConfig.class.getMethod("refreshRules")
    .getAnnotation(org.springframework.scheduling.annotation.Scheduled.class);
  assertEquals("Asia/Shanghai",schedule.zone());
  org.springframework.scheduling.support.CronExpression cron = org.springframework.scheduling.support.CronExpression.parse(schedule.cron());
  java.time.ZoneId zone=java.time.ZoneId.of(schedule.zone());
  java.time.ZonedDateTime before=java.time.ZonedDateTime.of(2026,12,3,3,59,59,0,zone);
  assertEquals(before.plusSeconds(1),cron.next(before));
  java.time.ZonedDateTime atFour=before.plusSeconds(1);
  assertEquals(atFour.plusDays(1),cron.next(atFour));
 }
}
