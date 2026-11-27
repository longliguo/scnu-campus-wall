package edu.scnu.campuswall.infrastructure.adapter.port;

import edu.scnu.campuswall.domain.post.adapter.port.IPostSearchPort;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchSyncCommandEntity;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchSyncResultVO;
import edu.scnu.campuswall.infrastructure.gateway.ElasticsearchPostGateway;
import edu.scnu.campuswall.infrastructure.gateway.dto.PostSearchBulkRequestDTO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchHitEntity;
import edu.scnu.campuswall.infrastructure.gateway.ElasticsearchPostSearchGateway;
import edu.scnu.campuswall.infrastructure.gateway.dto.PostSearchQueryRequestDTO;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchDocumentEntity;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** 将领域搜索数据转换为 ES 文档，由 Gateway 执行远端请求。 */
@Component
@Profile("local")
public class ElasticsearchPostPort implements IPostSearchPort {
    private final ElasticsearchPostGateway gateway;
    private final ElasticsearchPostSearchGateway search;

    public ElasticsearchPostPort(ElasticsearchPostGateway gateway, ElasticsearchPostSearchGateway search) {
        this.gateway = gateway;
        this.search = search;
    }

    @Override
    public List<PostSearchSyncResultVO> write(List<PostSearchSyncCommandEntity> commands) {
        List<PostSearchBulkRequestDTO> requests = commands.stream().map(command -> {
            PostSearchDocumentEntity document = command.document();
            return new PostSearchBulkRequestDTO(command.taskId(), document.id(), Map.of(
                    "post_id", document.id(), "author_id", document.authorId(),
                    "content", document.content(), "category", document.category(),
                    "is_pinned", document.pinned() ? 1 : 0, "pin_order", document.pinOrder(),
                    "create_time", document.createdAt().toString(), "removed", document.removed()));
        }).toList();
        return gateway.bulk(requests).stream().map(result -> new PostSearchSyncResultVO(
                result.taskId(), result.success(), result.errorReason())).toList();
    }
    @Override
    public List<PostSearchHitEntity> search(String keyword, String category, String author,
                                            long offset, int limit, PageCursor cursor) {
        List<Object> after = cursor == null ? List.of() : List.of(
                cursor.pinned(), cursor.rank(), cursor.time().toString(), cursor.id());
        return search.search(new PostSearchQueryRequestDTO(keyword, category, author, offset, limit, after)).stream()
                .map(hit -> new PostSearchHitEntity(hit.postId(), new PageCursor(hit.pinned(), hit.rank(),
                        Instant.parse(hit.time()), hit.postId()))).toList();
    }
}
