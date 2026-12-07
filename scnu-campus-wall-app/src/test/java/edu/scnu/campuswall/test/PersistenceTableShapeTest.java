package edu.scnu.campuswall.test;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

class PersistenceTableShapeTest {
    @Test
    void tableObjectsMapEveryColumnWithoutQueryProjectionFields() throws Exception {
        Path root = Path.of(System.getProperty("user.dir"));
        if (!Files.exists(root.resolve("docs/database/mysql-schema.sql"))) root = root.getParent();
        String schema = Files.readString(root.resolve("docs/database/mysql-schema.sql"));
        String[][] mappings = {{"PostPO", "post"}, {"CommentPO", "post_comment"},
                {"MediaPO", "media_object"}, {"NotificationPO", "notification"},
                {"ChatConversationPO", "chat_conversation"}, {"ChatMemberPO", "chat_member"}, {"ChatMessagePO", "chat_message"},
                {"CampusUserPO", "campus_user"}, {"TaskPO", "task"}, {"PostMediaPO", "post_media"},
                {"PostCategoryPO", "post_category"}, {"PostFavoritePO", "post_favorite"},
                {"AdminAccountPO", "admin_user"}, {"ReportPO", "post_report"}, {"ReportMediaPO", "report_media"}, {"FeedbackPO", "feedback"},
                {"AuditPO", "content_audit"}, {"AuditPhrasePO", "audit_prohibited_phrase"}, {"AuditTemplatePO", "audit_advertising_template"},
                {"AuditConclusionPO", "audit_conclusion"}, {"SystemConfigPO", "system_config"}};
        for (String[] mapping : mappings) {
            Matcher table = Pattern.compile("CREATE TABLE (?:IF NOT EXISTS )?" + mapping[1] + " \\((.*?)\n\\) ENGINE", Pattern.DOTALL).matcher(schema);
            assertTrue(table.find(), mapping[1]);
            Matcher column = Pattern.compile("(?m)^ +([a-z_]+) (?:CHAR|VARCHAR|VARBINARY|BIGINT|INT|TINYINT|DATETIME|SMALLINT|JSON|LONGTEXT)\\b",
                    Pattern.CASE_INSENSITIVE).matcher(table.group(1));
            java.util.HashSet<String> expected = new java.util.HashSet<String>();
            while (column.find()) {
                String name = column.group(1).replaceFirst("^is_", "");
                StringBuilder property = new StringBuilder();
                boolean upper = false;
                for (char character : name.toCharArray()) {
                    if (character == '_') upper = true;
                    else { property.append(upper ? Character.toUpperCase(character) : character); upper = false; }
                }
                expected.add(property.toString());
            }
            Class<?> type = Class.forName("edu.scnu.campuswall.infrastructure.dao.po." + mapping[0]);
            Set<String> actual = Arrays.stream(type.getDeclaredFields()).filter((Field field) -> !Modifier.isStatic(field.getModifiers()))
                    .map(Field::getName).collect(Collectors.toSet());
            assertEquals(expected, actual, mapping[0]);
            if (Set.of("AuditPhrasePO", "AuditTemplatePO", "AuditConclusionPO").contains(mapping[0])) {
                assertEquals(String.class, type.getDeclaredField("id").getType(), mapping[0]);
                assertTrue(table.group(1).contains("id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin"));
                assertTrue(table.group(1).contains("ON UPDATE CURRENT_TIMESTAMP(6)"));
            }
        }
    }
}
