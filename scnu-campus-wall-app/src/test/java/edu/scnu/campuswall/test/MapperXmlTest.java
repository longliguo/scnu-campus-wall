package edu.scnu.campuswall.test;

import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalNotificationRepository;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import java.io.InputStream;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertTrue;

class MapperXmlTest {
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "insertPostLike | INSERT INTO post_like (post_id, user_id) VALUES (?, ?) | postId",
            "deletePostLike | DELETE FROM post_like WHERE post_id = ? AND user_id = ? | postId",
            "insertPostFavorite | INSERT INTO post_favorite (post_id, user_id) VALUES (?, ?) | postId",
            "deletePostFavorite | DELETE FROM post_favorite WHERE post_id = ? AND user_id = ? | postId",
            "insertCommentLike | INSERT INTO comment_like (comment_id, user_id) VALUES (?, ?) | commentId",
            "deleteCommentLike | DELETE FROM comment_like WHERE comment_id = ? AND user_id = ? | commentId"
    })
    void interactionStatementsTargetExplicitRelations(String statement, String expectedSql, String targetParameter)
            throws Exception {
        String resource = "mybatis/mapper/InteractionMapper.xml";
        Configuration configuration = new Configuration();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            org.junit.jupiter.api.Assertions.assertNotNull(input, resource);
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        BoundSql sql = configuration.getMappedStatement("edu.scnu.campuswall.infrastructure.dao.IInteractionDao." + statement)
                .getBoundSql(java.util.Map.of(targetParameter, "target", "userId", "user"));
        org.junit.jupiter.api.Assertions.assertEquals(expectedSql, sql.getSql().replaceAll("\\s+", " ").strip());
        org.junit.jupiter.api.Assertions.assertEquals(java.util.List.of(targetParameter, "userId"),
                sql.getParameterMappings().stream().map(ParameterMapping::getProperty).toList());
    }

    @ParameterizedTest
    @CsvSource({"Post,Posts", "Interaction,Comments", "Profile,Users", "Report,Reports", "Feedback,Feedback"})
    void numberedQueriesBindOffsetAndShareCountFilters(String mapper, String object) throws Exception {
        Configuration configuration = new Configuration();
        String resource = "mybatis/mapper/" + mapper + "Mapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        java.util.Map<String, Object> parameters = java.util.Map.of("keyword", "example", "status", "pending", "postId", "post", "limit", 20, "offset", 40L);
        String prefix = "edu.scnu.campuswall.infrastructure.dao.I" + mapper + "Dao.";
        BoundSql page = configuration.getMappedStatement(prefix + "list" + object + "ForModerationPage").getBoundSql(parameters);
        BoundSql count = configuration.getMappedStatement(prefix + "count" + object + "ForModeration").getBoundSql(parameters);
        String pageSql = page.getSql().replaceAll("\\s+", " ").strip();
        String countSql = count.getSql().replaceAll("\\s+", " ").strip();
        assertTrue(pageSql.endsWith("LIMIT ? OFFSET ?"));
        assertTrue(countSql.startsWith("SELECT COUNT(*) FROM"));
        org.junit.jupiter.api.Assertions.assertEquals(pageSql.substring(pageSql.indexOf(" FROM "), pageSql.indexOf(" ORDER BY")), countSql.substring(countSql.indexOf(" FROM ")));
        assertTrue(page.getParameterMappings().stream().map(ParameterMapping::getProperty).toList().containsAll(java.util.List.of("limit", "offset")));
    }

    @Test
    void allMapperXmlFilesParse() throws Exception {
        Configuration configuration = new Configuration();
        for (String name : java.util.List.of("Profile", "UserSession", "Post", "Media", "Interaction", "Report", "Feedback", "Category", "Notification", "Task", "PostSearchDocument", "Audit", "AuditPolicy")) {
            String resource = "mybatis/mapper/" + name + "Mapper.xml";
            try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
                org.junit.jupiter.api.Assertions.assertNotNull(input, resource);
                new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
            }
        }
    }

    @Test
    void profileMapperXmlDefinesQueries() throws Exception {
        String resource = "mybatis/mapper/ProfileMapper.xml";
        Configuration configuration = new Configuration();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            org.junit.jupiter.api.Assertions.assertNotNull(input);
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        assertTrue(configuration.hasStatement("edu.scnu.campuswall.infrastructure.dao.IProfileDao.getProfileByCode"));
        assertTrue(configuration.hasStatement("edu.scnu.campuswall.infrastructure.dao.IProfileDao.updateProfile"));
    }

    @Test
    void notificationMapperPaginatesUnreadRowsInStableOrder() throws Exception {
        String resource = "mybatis/mapper/NotificationMapper.xml";
        Configuration configuration = new Configuration();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            org.junit.jupiter.api.Assertions.assertNotNull(input, resource);
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        BoundSql sql = configuration.getMappedStatement("edu.scnu.campuswall.infrastructure.dao.INotificationDao.listNotifications")
                .getBoundSql(java.util.Map.of("recipient", "u", "type", "like", "unreadOnly", true,
                        "limit", 21, "offset", 20L));
        assertTrue(sql.getSql().contains("ISNULL(n.read_time)"));
        assertTrue(sql.getSql().contains("ORDER BY n.create_time DESC, n.id DESC"));
        assertTrue(sql.getSql().contains("LIMIT ? OFFSET ?"));
        org.junit.jupiter.api.Assertions.assertEquals(java.util.List.of("recipient", "type", "limit", "offset"),
                sql.getParameterMappings().stream().map((ParameterMapping mapping) -> mapping.getProperty()).toList());
    }

    @Test
    void notificationPagesHandleFullLastAndEmptyPages() {
        LocalNotificationRepository repository =
                new edu.scnu.campuswall.infrastructure.adapter.repository.LocalNotificationRepository();
        ArrayList<NotificationEntity> expected =
                new java.util.ArrayList<edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity>();
        for (int i = 0; i < 205; i++) {
            expected.add(repository.add("recipient", "actor", "like", "post", null, "preview"));
        }
        expected.sort(java.util.Comparator.comparing(
                        edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity::createdAt)
                .thenComparing(edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity::id).reversed());
        for (int page = 1; page <= 3; page++) {
            int start = (page - 1) * 100;
            PageVO<NotificationEntity> result = repository.findByRecipient("recipient", "like", true, page, 100, null);
            org.junit.jupiter.api.Assertions.assertEquals(
                    expected.subList(start, Math.min(start + 100, expected.size())), result.items());
            org.junit.jupiter.api.Assertions.assertEquals(page < 3, result.hasMore());
        }
        PageVO<NotificationEntity> empty = repository.findByRecipient("recipient", "like", true, 4, 100, null);
        assertTrue(empty.items().isEmpty());
        org.junit.jupiter.api.Assertions.assertFalse(empty.hasMore());
    }

    @Test
    void postMapperProvidesStablePagination() throws Exception {
        String resource = "mybatis/mapper/PostMapper.xml";
        Configuration configuration = new Configuration();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            org.junit.jupiter.api.Assertions.assertNotNull(input);
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        BoundSql sql = configuration.getMappedStatement("edu.scnu.campuswall.infrastructure.dao.IPostDao.listPosts")
                .getBoundSql(java.util.Map.of("hot", false, "category", "life", "keyword", "test", "author", "u", "limit", 21, "offset", 0));
        assertTrue(sql.getSql().contains("p.category_id"));
        org.junit.jupiter.api.Assertions.assertFalse(sql.getSql().contains("MATCH(p.content)"));
        org.junit.jupiter.api.Assertions.assertFalse(sql.getSql().contains("LOCATE("));
        BoundSql indexed = configuration.getMappedStatement("edu.scnu.campuswall.infrastructure.dao.IPostDao.listPosts")
                .getBoundSql(java.util.Map.of("hot", false, "keyword", "校园", "searchPhrase", "\"校园\"",
                        "limit", 21, "offset", 0));
        org.junit.jupiter.api.Assertions.assertFalse(indexed.getSql().contains("MATCH(p.content)"));
        org.junit.jupiter.api.Assertions.assertFalse(indexed.getSql().contains("MAX_EXECUTION_TIME"));
        org.junit.jupiter.api.Assertions.assertFalse(indexed.getSql().contains("LOCATE("));
        assertTrue(indexed.getSql().contains("LIMIT ? OFFSET ?"));
        assertTrue(sql.getSql().contains("p.is_deleted = 0"));
        org.junit.jupiter.api.Assertions.assertFalse(sql.getSql().contains("STRAIGHT_JOIN"));
        org.junit.jupiter.api.Assertions.assertFalse(sql.getSql().contains("EXISTS (SELECT 1 FROM campus_user"));
        org.junit.jupiter.api.Assertions.assertFalse(sql.getSql().contains("EXISTS (SELECT 1 FROM post_category"));

        String favorites = configuration.getMappedStatement("edu.scnu.campuswall.infrastructure.dao.IPostDao.listFavoritePostsByUserId")
                .getBoundSql(java.util.Map.of("userId", "u", "limit", 21, "offset", 20L)).getSql();
        assertTrue(favorites.contains("JOIN post p ON p.id = f.post_id"));
        org.junit.jupiter.api.Assertions.assertFalse(favorites.contains("JOIN campus_user"));
        assertTrue(favorites.contains("p.is_deleted = 0"));
        assertTrue(favorites.contains("ORDER BY f.create_time DESC, f.id DESC"));
        assertTrue(favorites.contains("LIMIT ? OFFSET ?"));
        assertTrue(sql.getSql().contains("p.is_pinned DESC"));
        assertTrue(sql.getSql().contains("LIMIT ? OFFSET ?"));
    }
}
