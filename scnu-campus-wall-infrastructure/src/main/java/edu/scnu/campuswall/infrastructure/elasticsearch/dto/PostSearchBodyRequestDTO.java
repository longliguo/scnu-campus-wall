package edu.scnu.campuswall.infrastructure.elasticsearch.dto;

import com.alibaba.fastjson.annotation.JSONField;
import com.alibaba.fastjson2.annotation.JSONType;
import com.alibaba.fastjson2.JSONWriter;
import java.util.List;

/** ES 搜索请求体；内部类型仅组织该协议的查询、排序与游标结构。 */
public record PostSearchBodyRequestDTO(Integer size, @JSONField(name = "_source") Boolean source,
        @JSONField(name = "track_total_hits") Boolean trackTotalHits, String timeout,
        QueryDTO query, List<SortDTO> sort, Long from,
        @JSONField(name = "search_after") SearchAfterDTO searchAfter) {
    public record QueryDTO(BoolDTO bool) {}
    public record BoolDTO(List<FilterDTO> filter) {}
    public record FilterDTO(@JSONField(name = "match_phrase") ContentDTO matchPhrase, TermDTO term) {}
    public record ContentDTO(String content) {}
    public record TermDTO(Boolean removed, String category, @JSONField(name = "author_id") String authorId) {}
    public record SortDTO(@JSONField(name = "is_pinned") String pinned,
            @JSONField(name = "pin_order") String pinOrder,
            @JSONField(name = "create_time") TimeSortDTO createTime,
            @JSONField(name = "post_id") String postId) {}
    public record TimeSortDTO(String order, String format) {}
    @JSONType(orders = {"priority", "rank", "time", "id"}, serializeFeatures = JSONWriter.Feature.BeanToArray)
    public record SearchAfterDTO(Integer priority, Long rank, String time, String id) {}
}
