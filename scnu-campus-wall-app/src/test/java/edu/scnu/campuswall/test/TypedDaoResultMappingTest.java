package edu.scnu.campuswall.test;

import edu.scnu.campuswall.infrastructure.dao.IInteractionDao;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import edu.scnu.campuswall.infrastructure.dao.INotificationDao;
import edu.scnu.campuswall.infrastructure.dao.IPostDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.po.ProfilePO;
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
    void favoriteProjectionMapsTimestampAndCursorId() throws Exception {
        Instant createdAt = Instant.parse("2026-11-28T09:10:11.123456Z");
        ResultSet rows = rows(new String[]{"id", "create_time", "favorite_time", "favorite_id", "remove_time"},
                new int[]{Types.VARCHAR, Types.TIMESTAMP, Types.TIMESTAMP, Types.VARCHAR, Types.TIMESTAMP});
        when(rows.getString("id")).thenReturn("post-1");
        when(rows.getTimestamp("create_time")).thenReturn(Timestamp.from(createdAt));
        when(rows.getTimestamp("favorite_time")).thenReturn(Timestamp.from(createdAt.plusSeconds(15)));
        when(rows.getString("favorite_id")).thenReturn("favorite-9");

        MappedStatement query = query("Post", "listFavoritePostsByUserId");
        List<?> mapped = read(query, rows, Map.of("userId", "user-1", "limit", 2, "offset", 0));
        assertEquals(1, mapped.size());
        assertEquals(createdAt, property(query, mapped, "createTime"));
        assertEquals(createdAt.plusSeconds(15), property(query, mapped, "favoriteTime"));
        assertEquals("favorite-9", property(query, mapped, "favoriteId"));
        assertNull(property(query, mapped, "removeTime"));
    }

    @Test
    void interactionProjectionMapsBigintAndBooleanWithAbsentId() throws Exception {
        ResultSet rows = rows(new String[]{"likes", "comments", "liked", "favorited"},
                new int[]{Types.BIGINT, Types.BIGINT, Types.INTEGER, Types.INTEGER});
        when(rows.getObject("likes")).thenReturn(3_000_000_000L);
        when(rows.getLong("likes")).thenReturn(3_000_000_000L);
        when(rows.getObject("comments")).thenReturn(7L);
        when(rows.getLong("comments")).thenReturn(7L);
        when(rows.getObject("liked")).thenReturn(1);
        when(rows.getObject("favorited")).thenReturn(0);
        when(rows.getBoolean("liked")).thenReturn(true);

        MappedStatement query = query("Interaction", "getPostInteractionByPostId");
        List<?> mapped = read(query, rows, Map.of("postId", "post-1", "userId", "user-1"));
        assertEquals(1, mapped.size());
        assertEquals(3_000_000_000L, property(query, mapped, "likes"));
        assertEquals(7L, property(query, mapped, "comments"));
        assertEquals(true, property(query, mapped, "liked"));
        assertEquals(false, property(query, mapped, "favorited"));
        assertNull(property(query, mapped, "id"));
    }

    @Test
    void ordinaryCommentProjectionLeavesHeatAbsent() throws Exception {
        ResultSet rows = rows(new String[]{"id", "create_time"}, new int[]{Types.VARCHAR, Types.TIMESTAMP});
        when(rows.getString("id")).thenReturn("comment-1");

        MappedStatement query = query("Interaction", "getCommentById");
        List<?> mapped = read(query, rows, Map.of("id", "comment-1"));
        assertEquals(1, mapped.size());
        assertEquals("comment-1", property(query, mapped, "id"));
        assertNull(property(query, mapped, "heat"));
    }

    @Test
    void heatedCommentProjectionMapsLongHeat() throws Exception {
        ResultSet rows = rows(new String[]{"id", "heat"}, new int[]{Types.VARCHAR, Types.BIGINT});
        when(rows.getString("id")).thenReturn("comment-1");
        when(rows.getLong("heat")).thenReturn(12L);

        MappedStatement query = query("Interaction", "listRootCommentsByPostId");
        List<?> mapped = read(query, rows, Map.of("postId", "post-1", "byHeat", true, "limit", 2, "offset", 0));
        assertEquals(1, mapped.size());
        assertEquals(12L, property(query, mapped, "heat"));
    }

    @Test
    void mediaProjectionMapsBinaryObjectKey() throws Exception {
        ResultSet rows = rows(new String[]{"id", "user_code", "content_type", "bucket_name", "object_key"},
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARBINARY});
        byte[] key = "images/校园".getBytes(StandardCharsets.UTF_8);
        when(rows.getString("id")).thenReturn("media-1");
        when(rows.getString("user_code")).thenReturn("user-1");
        when(rows.getString("content_type")).thenReturn("image/png");
        when(rows.getString("bucket_name")).thenReturn("campus");
        when(rows.getBytes("object_key")).thenReturn(key);

        MappedStatement query = query("Media", "getReadyMediaByCode");
        List<?> mapped = read(query, rows, Map.of("code", "image-1"));
        assertEquals(1, mapped.size());
        assertEquals("media-1", property(query, mapped, "id"));
        assertEquals("user-1", property(query, mapped, "userCode"));
        assertEquals("image/png", property(query, mapped, "contentType"));
        assertEquals("campus", property(query, mapped, "bucketName"));
        assertArrayEquals(key, (byte[]) property(query, mapped, "objectKey"));
    }

    @Test
    void singleProfileProjectionReusesSummaryAndAllowsAbsentAvatar() throws Exception {
        ResultSet rows = rows(new String[]{"user_code", "nickname", "verification_status", "campus_role", "media_code"},
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARCHAR});
        when(rows.getString("user_code")).thenReturn("user-1");
        when(rows.getString("nickname")).thenReturn("访客");
        when(rows.getString("verification_status")).thenReturn("pending");
        when(rows.getString("campus_role")).thenReturn("student");

        MappedStatement query = query("Profile", "getProfileByCode");
        List<?> mapped = read(query, rows, Map.of("code", "user-1", "lock", true));
        assertEquals(List.of(new ProfilePO("user-1", "访客", "pending", "student", null)), mapped);
    }

    @Test
    void notificationProjectionPreservesOptionalCommentAndTimestampPrecision() throws Exception {
        ResultSet rows = rows(new String[]{"id", "event_type", "post_id", "comment_id", "preview", "create_time", "user_code"},
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.TIMESTAMP, Types.VARCHAR});
        Instant createdAt = Instant.parse("2026-11-28T09:10:11.123456Z");
        when(rows.getString("id")).thenReturn("notice-1");
        when(rows.getString("event_type")).thenReturn("like");
        when(rows.getString("post_id")).thenReturn("post-1");
        when(rows.getString("preview")).thenReturn("预览");
        when(rows.getTimestamp("create_time")).thenReturn(Timestamp.from(createdAt));
        when(rows.getString("user_code")).thenReturn("actor-1");

        MappedStatement query = query("Notification", "listNotifications");
        List<?> mapped = read(query, rows, Map.of("recipient", "user-1", "type", "like", "limit", 2, "offset", 0));
        assertEquals(1, mapped.size());
        assertEquals("notice-1", property(query, mapped, "id"));
        assertEquals("like", property(query, mapped, "eventType"));
        assertEquals("post-1", property(query, mapped, "postId"));
        assertNull(property(query, mapped, "commentId"));
        assertEquals("预览", property(query, mapped, "preview"));
        assertEquals(createdAt, property(query, mapped, "createTime"));
        assertEquals("actor-1", property(query, mapped, "userCode"));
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
