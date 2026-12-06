package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.post.adapter.repository.IPostSearchSyncRepository;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchSyncTaskEntity;
import edu.scnu.campuswall.domain.post.service.impl.PostSearchSyncServiceImpl;
import edu.scnu.campuswall.infrastructure.adapter.port.ElasticsearchPostPort;
import edu.scnu.campuswall.infrastructure.elasticsearch.ElasticsearchPostClient;
import edu.scnu.campuswall.infrastructure.elasticsearch.ElasticsearchPostSearchClient;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchQueryRequestDTO;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.mybatis.spring.SqlSessionTemplate;
import org.mockito.AdditionalAnswers;
import org.mockito.Mockito;
import org.springframework.context.ConfigurableApplicationContext;
import static org.junit.jupiter.api.Assertions.*;

/** 使用真实任务、投影、同步服务和ES；只限定领取专用帖子的任务，避免处理既有业务。 */
final class LocalBusinessSearchCheck implements AutoCloseable {
    private final SqlSessionTemplate sql;
    private final IPostSearchSyncRepository original;
    private final ElasticsearchPostPort port;
    private final ElasticsearchPostSearchClient reader;
    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private final URI endpoint;
    private final String authorization;
    private final String index = "admin-chain-check-" + UUID.randomUUID();
    private boolean used;

    LocalBusinessSearchCheck(ConfigurableApplicationContext context) {
        sql = context.getBean(SqlSessionTemplate.class);
        original = context.getBean(IPostSearchSyncRepository.class);
        endpoint = URI.create(context.getEnvironment().getRequiredProperty("campus.elasticsearch.endpoint"));
        assertTrue(List.of("localhost", "127.0.0.1").contains(endpoint.getHost()));
        String user = context.getEnvironment().getRequiredProperty("campus.elasticsearch.user");
        String password = context.getEnvironment().getRequiredProperty("campus.elasticsearch.password");
        authorization = "Basic " + Base64.getEncoder().encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8));
        reader = new ElasticsearchPostSearchClient(http, endpoint, user, password, index);
        port = new ElasticsearchPostPort(new ElasticsearchPostClient(http, endpoint, user, password, index), reader);
    }

    void sync(String post, boolean visible) throws Exception {
        List<Long> taskIds = sql.selectList("localAdminFixture.listPendingPostTaskIds", Map.of("post", post));
        assertFalse(taskIds.isEmpty(), "审批或删除必须真实登记同步任务");
        IPostSearchSyncRepository scoped = Mockito.mock(IPostSearchSyncRepository.class, AdditionalAnswers.delegatesTo(original));
        Mockito.doReturn(taskIds.stream().map((Long id) -> new PostSearchSyncTaskEntity(id, post)).toList())
                .when(scoped).pending(Mockito.anyInt());
        used = true;
        new PostSearchSyncServiceImpl(scoped, port).syncPendingTasks();
        assertTrue(sql.<Long>selectList("localAdminFixture.listPendingPostTaskIds", Map.of("post", post)).isEmpty());
        Long unsuccessful = sql.selectOne("localAdminFixture.countUnsuccessfulPostTasks", Map.of("post", post));
        assertEquals(0L, unsuccessful);
        assertEquals(200, http.send(HttpRequest.newBuilder(endpoint.resolve("/" + index + "/_refresh"))
                .header("Authorization", authorization).POST(HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.discarding()).statusCode());
        if (visible) {
            assertEquals(post, reader.search(new PostSearchQueryRequestDTO("回滚联调", null, null, 0L, 20, null)).get(0).postId());
        } else {
            assertTrue(reader.search(new PostSearchQueryRequestDTO("回滚联调", null, null, 0L, 20, null)).isEmpty());
        }
    }

    @Override
    public void close() throws Exception {
        if (used) {
            int status = http.send(HttpRequest.newBuilder(endpoint.resolve("/" + index))
                    .header("Authorization", authorization).DELETE().build(), HttpResponse.BodyHandlers.discarding()).statusCode();
            assertTrue(status == 200 || status == 404, "清理本次独立搜索索引");
        }
    }
}
