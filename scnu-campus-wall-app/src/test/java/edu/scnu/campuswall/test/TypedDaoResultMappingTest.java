package edu.scnu.campuswall.test;

import edu.scnu.campuswall.infrastructure.dao.IInteractionDao;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import edu.scnu.campuswall.infrastructure.dao.INotificationDao;
import edu.scnu.campuswall.infrastructure.dao.IPostDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.executor.resultset.DefaultResultSetHandler;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.RowBounds;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TypedDaoResultMappingTest {

    @Test
    void fixedQueriesExposeTypedRows() {
        for (Class<?> dao : List.of(IPostDao.class, IInteractionDao.class, IProfileDao.class, IMediaDao.class,
                INotificationDao.class)) {
            for (Method method : dao.getDeclaredMethods()) {
                assertFalse(method.getGenericReturnType().getTypeName().contains(Map.class.getName()),
                        method.toGenericString());
            }
        }
    }

    @Test
    void favoriteTableMapsItsOwnTimestampAndCursorId() throws Exception {
        Instant createdAt = Instant.parse("2026-11-28T09:10:11.123456Z");
        ResultSet rows = rows(new String[]{"id", "post_id", "create_time"},
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.TIMESTAMP});
        when(rows.getString("id")).thenReturn("favorite-9");
        when(rows.getString("post_id")).thenReturn("post-1");
        when(rows.getTimestamp("create_time")).thenReturn(Timestamp.from(createdAt));
        MappedStatement query = query("Post", "listFavoritePostsByUserId");
        List<?> mapped = read(query, rows, Map.of("userId", "user-1", "limit", 2, "offset", 0));
        assertEquals(1, mapped.size());
        assertEquals(createdAt, property(query, mapped, "createTime"));
        assertEquals("favorite-9", property(query, mapped, "id"));
        assertEquals("post-1", property(query, mapped, "postId"));
    }

    @Test
    void countQueriesMapBigintAsScalarWithoutLosingPrecision() throws Exception {
        ResultSet rows = rows(new String[]{"total"}, new int[]{Types.BIGINT});
        when(rows.getLong("total")).thenReturn(3_000_000_000L);
        MappedStatement query = query("Interaction", "countPostLikesByPostIds");
        assertEquals(List.of(3_000_000_000L), read(query, rows, Map.of("postIds", List.of("post-1"))));
        ResultSet comments = rows(new String[]{"total"}, new int[]{Types.BIGINT});
        when(comments.getLong("total")).thenReturn(7L);
        assertEquals(List.of(7L), read(query("Interaction", "countCommentsByPostIds"), comments,
                Map.of("postIds", List.of("post-1"))));
        ResultSet liked = rows(new String[]{"liked"}, new int[]{Types.INTEGER});
        when(liked.getBoolean("liked")).thenReturn(true);
        assertEquals(List.of(true), read(query("Interaction", "getCommentLikedByUserId"), liked,
                Map.of("id", "comment-1", "userId", "user-1")));
    }

    @Test
    void commentTableMapsInternalAuthorAndLeavesOptionalMediaAbsent() throws Exception {
        ResultSet rows = rows(new String[]{"id", "author_id", "create_time"},
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.TIMESTAMP});
        when(rows.getString("id")).thenReturn("comment-1");
        when(rows.getString("author_id")).thenReturn("internal-user");
        MappedStatement query = query("Interaction", "getCommentById");
        List<?> mapped = read(query, rows, Map.of("id", "comment-1"));
        assertEquals(1, mapped.size());
        assertEquals("comment-1", property(query, mapped, "id"));
        assertEquals("internal-user", property(query, mapped, "authorId"));
        assertNull(property(query, mapped, "mediaId"));
    }

    @Test
    void heatIsReturnedAsAnIndependentScalar() throws Exception {
        ResultSet rows = rows(new String[]{"heat"}, new int[]{Types.BIGINT});
        when(rows.getLong("heat")).thenReturn(12L);
        assertEquals(List.of(12L), read(query("Interaction", "countCommentHeatById"), rows, Map.of("id", "comment-1")));
    }

    @Test
    void mediaProjectionMapsBinaryObjectKey() throws Exception {
        ResultSet rows = rows(new String[]{"id", "owner_id", "content_type", "bucket_name", "object_key"},
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARBINARY});
        byte[] key = "images/校园".getBytes(StandardCharsets.UTF_8);
        when(rows.getString("id")).thenReturn("media-1");
        when(rows.getString("owner_id")).thenReturn("user-1");
        when(rows.getString("content_type")).thenReturn("image/png");
        when(rows.getString("bucket_name")).thenReturn("campus");
        when(rows.getBytes("object_key")).thenReturn(key);

        MappedStatement query = query("Media", "getReadyMediaByCode");
        List<?> mapped = read(query, rows, Map.of("code", "image-1"));
        assertEquals(1, mapped.size());
        assertEquals("media-1", property(query, mapped, "id"));
        assertEquals("user-1", property(query, mapped, "ownerId"));
        assertEquals("image/png", property(query, mapped, "contentType"));
        assertEquals("campus", property(query, mapped, "bucketName"));
        assertArrayEquals(key, (byte[]) property(query, mapped, "objectKey"));
    }

    @Test
    void singleUserTableAllowsAbsentAvatarAndRole() throws Exception {
        ResultSet rows = rows(new String[]{"id", "user_code", "nickname", "verification_status"},
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARCHAR});
        when(rows.getString("id")).thenReturn("internal-user");
        when(rows.getString("user_code")).thenReturn("user-1");
        when(rows.getString("nickname")).thenReturn("访客");
        when(rows.getString("verification_status")).thenReturn("unverified");
        MappedStatement query = query("Profile", "getProfileByCode");
        List<?> mapped = read(query, rows, Map.of("code", "user-1", "lock", true));
        assertEquals(1, mapped.size());
        assertEquals("internal-user", property(query, mapped, "id"));
        assertEquals("user-1", property(query, mapped, "userCode"));
        assertEquals("访客", property(query, mapped, "nickname"));
        assertNull(property(query, mapped, "avatarMediaId"));
        assertNull(property(query, mapped, "campusRole"));
    }

    @Test
    void notificationProjectionPreservesOptionalCommentAndTimestampPrecision() throws Exception {
        ResultSet rows = rows(new String[]{"id", "event_type", "post_id", "comment_id", "preview", "create_time", "actor_id"},
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.TIMESTAMP, Types.VARCHAR});
        Instant createdAt = Instant.parse("2026-11-28T09:10:11.123456Z");
        when(rows.getString("id")).thenReturn("notice-1");
        when(rows.getString("event_type")).thenReturn("like");
        when(rows.getString("post_id")).thenReturn("post-1");
        when(rows.getString("preview")).thenReturn("预览");
        when(rows.getTimestamp("create_time")).thenReturn(Timestamp.from(createdAt));
        when(rows.getString("actor_id")).thenReturn("actor-1");

        MappedStatement query = query("Notification", "listNotifications");
        List<?> mapped = read(query, rows, Map.of("recipient", "user-1", "type", "like", "limit", 2, "offset", 0));
        assertEquals(1, mapped.size());
        assertEquals("notice-1", property(query, mapped, "id"));
        assertEquals("like", property(query, mapped, "eventType"));
        assertEquals("post-1", property(query, mapped, "postId"));
        assertNull(property(query, mapped, "commentId"));
        assertEquals("预览", property(query, mapped, "preview"));
        assertEquals(createdAt, property(query, mapped, "createTime"));
        assertEquals("actor-1", property(query, mapped, "actorId"));
    }

    @Test
    void emptyResultSetMapsToEmptyList() throws Exception {
        ResultSet rows = rows(new String[]{"id"}, new int[]{Types.VARCHAR});
        when(rows.next()).thenReturn(false);
        assertTrue(read(query("Notification", "listNotifications"), rows,
                Map.of("recipient", "user-1", "type", "like", "limit", 2, "offset", 0)).isEmpty());
    }

    private MappedStatement query(String mapper, String id) throws Exception {
        Configuration configuration = new Configuration();
        String resource = "mybatis/mapper/" + mapper + "Mapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        return configuration.getMappedStatement("edu.scnu.campuswall.infrastructure.dao.I" + mapper + "Dao." + id);
    }

    private ResultSet rows(String[] labels, int[] types) throws Exception {
        ResultSet rows = mock(ResultSet.class);
        ResultSetMetaData metadata = mock(ResultSetMetaData.class);
        when(rows.getMetaData()).thenReturn(metadata);
        when(rows.next()).thenReturn(true, false);
        when(metadata.getColumnCount()).thenReturn(labels.length);
        when(metadata.getColumnClassName(anyInt())).thenReturn(String.class.getName());
        for (int index = 0; index < labels.length; index++) {
            when(metadata.getColumnLabel(index + 1)).thenReturn(labels[index]);
            when(metadata.getColumnType(index + 1)).thenReturn(types[index]);
        }
        return rows;
    }

    private List<?> read(MappedStatement query, ResultSet rows, Map<String, ?> parameters) throws Exception {
        try (Statement statement = mock(Statement.class)) {
            when(statement.getResultSet()).thenReturn(rows);
            when(statement.getUpdateCount()).thenReturn(-1);
            return new DefaultResultSetHandler(null, query, null, null, query.getBoundSql(parameters),
                    RowBounds.DEFAULT).handleResultSets(statement);
        }
    }

    private Object property(MappedStatement query, List<?> mapped, String name) {
        return query.getConfiguration().newMetaObject(mapped.get(0)).getValue(name);
    }
}
