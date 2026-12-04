package edu.scnu.campuswall.test;

import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlPostRepository;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IPostDao;
import edu.scnu.campuswall.infrastructure.dao.ITaskDao;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.infrastructure.dao.po.PostPO;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PostSearchRegistrationTest {
    @Test
    void registersPublicationAndFirstRemovalButNotViewsOrRepeatedRemoval() {
        IPostDao posts = mock(IPostDao.class);
        IProfileDao ids = mock(IProfileDao.class);
        when(ids.getUserIdByCode("u1")).thenReturn("internal-user");
        when(posts.getCategoryIdByCode("life")).thenReturn("category-id");
        IMediaDao mediaIds = mock(IMediaDao.class);
        ITaskDao tasks = mock(ITaskDao.class);
        PostPO row = new PostPO();
        row.setId("p1");
        row.setAuthorId("internal-user");
        row.setCategoryId("category-id");
        row.setContent("校园测试");
        row.setPinned(false);
        row.setPinOrder(0L);
        row.setCreateTime(Instant.now());
        row.setViewCount(0L);
        edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO user = new edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO();
        user.setId("internal-user");
        user.setUserCode("u1");
        when(ids.listUsersByIds(List.of("internal-user"))).thenReturn(List.of(user));
        edu.scnu.campuswall.infrastructure.dao.po.PostCategoryPO category = new edu.scnu.campuswall.infrastructure.dao.po.PostCategoryPO();
        category.setId("category-id");
        category.setCode("life");
        category.setLabel("分享生活");
        category.setPublishable(true);
        when(posts.listCategoriesByIds(List.of("category-id"))).thenReturn(List.of(category));
        when(posts.getPostById(eq("p1"), anyBoolean())).thenReturn(row);
        when(posts.listPostMediaByPostIds(List.of("p1"))).thenReturn(List.of());
        MysqlPostRepository repository =
                new MysqlPostRepository(ids, mediaIds, posts, tasks);
        PostAggregate post = repository.find("p1").orElseThrow();

        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> repository.remove("p1", "another-user"));
        verify(posts, never()).updatePostDeleted(anyString());
        verifyNoInteractions(tasks);
        repository.insert(post);
        verify(tasks).insertTask("post_search_sync", "p1");
        clearInvocations(tasks);
        repository.view("p1");
        verifyNoInteractions(tasks);
        repository.remove("p1", "u1");
        verify(tasks).insertTask("post_search_sync", "p1");
        clearInvocations(tasks);
        row.setDeleted(true);
        repository.remove("p1", "u1");
        verifyNoInteractions(tasks);
        clearInvocations(posts);
        repository.view("p1");
        verify(posts, never()).updatePostViewCount(anyString(), anyLong());
        verify(posts).getPostById("p1", true);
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
        String pending = configuration.getMappedStatement(namespace + ".listPendingTasks")
                .getBoundSql(Map.of("limit", 200, "taskType", "post_search_sync")).getSql();
        assertTrue(pending.contains("task_type = ? AND status = 0"));
        assertTrue(pending.contains("ORDER BY id LIMIT ?"));
        assertTrue(pending.contains("business_id"));
        resource = "mybatis/mapper/PostSearchDocumentMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(input);
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        namespace = "edu.scnu.campuswall.infrastructure.dao.IPostSearchDocumentDao";
        String documents = configuration.getMappedStatement(namespace + ".listDocumentsByPostIds")
                .getBoundSql(Map.of("postIds", List.of("p1"))).getSql();
        assertTrue(documents.contains("p.is_deleted"));
        assertFalse(documents.contains("WHERE ISNULL(p.is_deleted)"));
        assertNotNull(MysqlPostRepository.class.getMethod("insert",
                edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate.class).getAnnotation(Transactional.class));
        assertNotNull(MysqlPostRepository.class.getMethod("remove", String.class, String.class).getAnnotation(Transactional.class));
    }
}
