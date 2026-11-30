package edu.scnu.campuswall.test;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class MapperJoinResponsibilitiesTest {
    @ParameterizedTest
    @CsvSource({"Post,getPostById", "Post,listVisiblePostsByIds", "Post,listPostMediaByPostIds",
            "PostSearchDocument,listDocumentsByPostIds", "Media,getReadyMediaByCode", "Interaction,getCommentById"})
    void ordinaryTableReadsDoNotJoinDisplayAssociations(String mapper, String method) throws Exception {
        String query = sql(mapper, method);
        if ("Media".equals(mapper)) {
            assertFalse(query.contains("FROM media_object m JOIN"));
            assertTrue(query.contains("p.is_deleted = 0"));
        } else {
            assertFalse(query.contains(" JOIN "));
        }
    }

    @ParameterizedTest
    @CsvSource({"Post,listPosts", "Notification,listNotifications", "Interaction,listRootCommentsByPostId",
            "Interaction,listRepliesByRootId"})
    void readsTrustAssociationIntegrityBeforePagination(String mapper, String method) throws Exception {
        String query = sql(mapper, method);
        assertFalse(query.contains(" JOIN "));
        assertFalse(query.contains("EXISTS (SELECT 1 FROM campus_user"));
        assertTrue(query.contains("ORDER BY"));
    }

    @Test
    void favoritesStillFilterVisibilityBeforeLimitAndKeepRelationshipOrdering() throws Exception {
        String query = sql("Post", "listFavoritePostsByUserId");
        assertTrue(query.contains("JOIN post p ON p.id = f.post_id"));
        assertFalse(query.contains("JOIN campus_user"));
        assertTrue(query.contains("p.is_deleted = 0"));
        assertFalse(query.contains("EXISTS (SELECT 1 FROM campus_user"));
        assertFalse(query.contains("EXISTS (SELECT 1 FROM post_category"));
        assertTrue(query.contains("ORDER BY f.create_time DESC, f.id DESC LIMIT"));
    }

    @Test
    void replyRankingAndAtomicReadBoundaryJoinAreRetained() throws Exception {
        String replies = sql("Interaction", "listReplyPreviewsByRootIds");
        assertFalse(replies.contains("JOIN media_object"));
        assertTrue(replies.contains("JOIN ranked_replies"));
        assertTrue(replies.contains("ranked.reply_position <= ?"));
        assertTrue(sql("Notification", "updateReadTimeThroughNotification").contains("JOIN notification anchor"));
        assertTrue(sql("UserSession", "getSessionOwnerByTokenHash").contains("JOIN campus_user"));
        assertTrue(sql("Media", "getReadyMediaOwnerByCode").contains("JOIN campus_user"));
    }

    @Test
    void replyPreviewsFilterDeletedCommentsBeforePerThreadRanking() throws Exception {
        String query = sql("Interaction", "listReplyPreviewsByRootIds");
        String rankedRows = query.substring(0, query.indexOf(") SELECT"));
        assertTrue(rankedRows.contains("r.is_deleted = 0"));
    }

    @Test
    void postAuthorAndCategoryFiltersRemainInDatabaseQueries() throws Exception {
        String page = sql("Post", "listPosts");
        assertTrue(page.contains("u.user_code = ?"));
        assertTrue(page.contains("c.code = ?"));
        String batch = sql("Post", "listVisiblePostsByIds");
        assertTrue(batch.contains("p.category_id = (SELECT c.id FROM post_category AS c WHERE c.code = ?)"));
        assertTrue(batch.contains("p.author_id = (SELECT u.id FROM campus_user AS u WHERE u.user_code = ?)"));
    }

    private String sql(String mapper, String method) throws Exception {
        String resource = "mybatis/mapper/" + mapper + "Mapper.xml";
        Configuration configuration = new Configuration();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(input);
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        return configuration.getMappedStatement("edu.scnu.campuswall.infrastructure.dao.I" + mapper + "Dao." + method)
                .getBoundSql(Map.of("postIds", List.of("post"), "rootIds", List.of("root"), "hot", false,
                        "limit", 21, "offset", 0L, "category", "life", "author", "author-code")).getSql().replaceAll("\\s+", " ").strip();
    }
}
