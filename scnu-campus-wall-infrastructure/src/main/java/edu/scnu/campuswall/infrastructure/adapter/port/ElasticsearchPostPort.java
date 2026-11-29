package edu.scnu.campuswall.infrastructure.adapter.port;

import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchBulkResponseDTO;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchHitResponseDTO;
import edu.scnu.campuswall.domain.post.adapter.port.IPostSearchPort;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchSyncCommandEntity;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchSyncResultVO;
import edu.scnu.campuswall.infrastructure.elasticsearch.ElasticsearchPostClient;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchBulkRequestDTO;
import org.springframework.stereotype.Component;

import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchHitEntity;
import edu.scnu.campuswall.infrastructure.elasticsearch.ElasticsearchPostSearchClient;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchQueryRequestDTO;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchDocumentEntity;
import java.time.Instant;
import java.util.List;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchDocumentRequestDTO;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchCursorRequestDTO;

/** 将领域搜索数据转换为 ES 文档，由 Elasticsearch 客户端执行请求。 */
@Component
public class ElasticsearchPostPort implements IPostSearchPort {
    private final ElasticsearchPostClient writeClient;
    private final ElasticsearchPostSearchClient searchClient;

    public ElasticsearchPostPort(ElasticsearchPostClient writeClient, ElasticsearchPostSearchClient searchClient) {
        this.writeClient = writeClient;
        this.searchClient = searchClient;
    }

    @Override
    public List<PostSearchSyncResultVO> write(List<PostSearchSyncCommandEntity> commands) {
        List<PostSearchBulkRequestDTO> requests = commands.stream().map((PostSearchSyncCommandEntity command) -> {
            PostSearchDocumentEntity document = command.document();
            return new PostSearchBulkRequestDTO(command.taskId(), document.id(), new PostSearchDocumentRequestDTO(
                    document.id(), document.authorId(), document.content(), document.category(),
                    document.pinned() ? 1 : 0, document.pinOrder(), document.createdAt().toString(), document.removed()));
        }).toList();
        return writeClient.bulk(requests).stream().map((PostSearchBulkResponseDTO result) -> new PostSearchSyncResultVO(
                result.taskId(), result.success(), result.errorReason())).toList();
    }
    @Override
    public List<PostSearchHitEntity> search(String keyword, String category, String author,
                                            long offset, int limit, PagePositionVO cursor) {
        PostSearchCursorRequestDTO after = cursor == null ? null : new PostSearchCursorRequestDTO(
                cursor.priority(), cursor.rank(), cursor.time().toString(), cursor.id());
        return searchClient.search(new PostSearchQueryRequestDTO(keyword, category, author, offset, limit, after)).stream()
                .map((PostSearchHitResponseDTO hit) -> new PostSearchHitEntity(hit.postId(), new PagePositionVO(hit.pinned(), hit.rank(),
                        Instant.parse(hit.time()), hit.postId()))).toList();
    }
}
