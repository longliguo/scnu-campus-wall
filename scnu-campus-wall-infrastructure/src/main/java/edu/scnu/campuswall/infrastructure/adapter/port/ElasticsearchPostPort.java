package edu.scnu.campuswall.infrastructure.adapter.port;

import edu.scnu.campuswall.infrastructure.gateway.dto.PostSearchBulkResultDTO;
import edu.scnu.campuswall.infrastructure.gateway.dto.PostSearchHitResponseDTO;
import edu.scnu.campuswall.domain.post.adapter.port.IPostSearchPort;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchSyncCommandEntity;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchSyncResultVO;
import edu.scnu.campuswall.infrastructure.gateway.ElasticsearchPostGateway;
import edu.scnu.campuswall.infrastructure.gateway.dto.PostSearchBulkRequestDTO;
import org.springframework.stereotype.Component;

import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchHitEntity;
import edu.scnu.campuswall.infrastructure.gateway.ElasticsearchPostSearchGateway;
import edu.scnu.campuswall.infrastructure.gateway.dto.PostSearchQueryRequestDTO;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchDocumentEntity;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** 将领域搜索数据转换为 ES 文档，由 Gateway 执行远端请求。 */
@Component
public class ElasticsearchPostPort implements IPostSearchPort {
    private final ElasticsearchPostGateway gateway;
    private final ElasticsearchPostSearchGateway search;

    public ElasticsearchPostPort(ElasticsearchPostGateway gateway, ElasticsearchPostSearchGateway search) {
        this.gateway = gateway;
        this.search = search;
    }

    @Override
    public List<PostSearchSyncResultVO> write(List<PostSearchSyncCommandEntity> commands) {
        List<PostSearchBulkRequestDTO> requests = commands.stream().map((PostSearchSyncCommandEntity command) -> {
            PostSearchDocumentEntity document = command.document();
            return new PostSearchBulkRequestDTO(command.taskId(), document.id(), Map.of(
                    "post_id", document.id(), "author_id", document.authorId(),
                    "content", document.content(), "category", document.category(),
                    "is_pinned", document.pinned() ? 1 : 0, "pin_order", document.pinOrder(),
                    "create_time", document.createdAt().toString(), "removed", document.removed()));
        }).toList();
        return gateway.bulk(requests).stream().map((PostSearchBulkResultDTO result) -> new PostSearchSyncResultVO(
                result.taskId(), result.success(), result.errorReason())).toList();
    }
    @Override
    public List<PostSearchHitEntity> search(String keyword, String category, String author,
                                            long offset, int limit, PagePositionVO cursor) {
        List<Object> after = cursor == null ? List.of() : List.of(
                cursor.priority(), cursor.rank(), cursor.time().toString(), cursor.id());
        return search.search(new PostSearchQueryRequestDTO(keyword, category, author, offset, limit, after)).stream()
                .map((PostSearchHitResponseDTO hit) -> new PostSearchHitEntity(hit.postId(), new PagePositionVO(hit.pinned(), hit.rank(),
                        Instant.parse(hit.time()), hit.postId()))).toList();
    }
}
