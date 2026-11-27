package edu.scnu.campuswall.test;

import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlPostRepository;
import edu.scnu.campuswall.infrastructure.dao.CampusIds;
import edu.scnu.campuswall.infrastructure.dao.IPostDao;
import edu.scnu.campuswall.infrastructure.dao.ITaskDao;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PostSearchRegistrationTest {
    @Test
    void registersPublicationAndFirstRemovalButNotViewsOrRepeatedRemoval() {
        IPostDao posts = mock(IPostDao.class);
        CampusIds ids = mock(CampusIds.class);
        ITaskDao tasks = mock(ITaskDao.class);
        HashMap<String, Object> row = new HashMap<String, Object>();
        row.put("id", "p1");
        row.put("user_code", "u1");
        row.put("code", "life");
        row.put("content", "校园测试");
        row.put("is_pinned", false);
        row.put("pin_order", 0L);
        row.put("create_time", Timestamp.from(Instant.now()));
        row.put("view_count", 0L);
        when(posts.find(eq("p1"), anyBoolean())).thenReturn(row);
        when(posts.media(List.of("p1"))).thenReturn(List.of());
        MysqlPostRepository repository =
                new MysqlPostRepository(ids, posts, tasks, mock(edu.scnu.campuswall.domain.post.adapter.port.IPostSearchPort.class));
        PostAggregate post = repository.find("p1").orElseThrow();

        repository.insert(post);
        verify(tasks).insert("post_search_sync", "p1");
        clearInvocations(tasks);
        repository.update("p1", current -> current.viewed());
        verifyNoInteractions(tasks);
        repository.update("p1", current -> current.remove("u1"));
        verify(tasks).insert("post_search_sync", "p1");
        clearInvocations(tasks);
        row.put("remove_time", Timestamp.from(Instant.now()));
        repository.update("p1", current -> current.remove("u1"));
        verifyNoInteractions(tasks);
    }

    @Test
    void taskQueriesExcludeFinishedTasksAndIncludeRemovedPosts() throws Exception {
        String resource = "mybatis/mapper/TaskMapper.xml";
        Configuration configuration = new Configuration();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(input);
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        String namespace = ITaskDao.class.getName();
        String pending = configuration.getMappedStatement(namespace + ".pending")
                .getBoundSql(Map.of("limit", 200, "taskType", "post_search_sync")).getSql();
        assertTrue(pending.contains("task_type = ? AND status = 0"));
        assertTrue(pending.contains("ORDER BY id LIMIT ?"));
        assertTrue(pending.contains("business_id"));
        resource = "mybatis/mapper/PostSearchMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(input);
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        namespace = "edu.scnu.campuswall.infrastructure.dao.IPostSearchDao";
        String documents = configuration.getMappedStatement(namespace + ".documents")
                .getBoundSql(Map.of("postIds", List.of("p1"))).getSql();
        String scan = configuration.getMappedStatement(namespace + ".scan")
                .getBoundSql(Map.of("upperId", "upper", "limit", 1000)).getSql();
        assertTrue(scan.contains("FORCE INDEX (PRIMARY)"));
        assertEquals(2, scan.split("STRAIGHT_JOIN").length - 1);
        assertFalse(scan.contains("OFFSET"));
        assertTrue(documents.contains("p.remove_time"));
        assertFalse(documents.contains("WHERE ISNULL(p.remove_time)"));
        assertNotNull(MysqlPostRepository.class.getMethod("insert",
                edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate.class).getAnnotation(Transactional.class));
        assertNotNull(MysqlPostRepository.class.getMethod("update", String.class,
                java.util.function.UnaryOperator.class).getAnnotation(Transactional.class));
    }
}
