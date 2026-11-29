package edu.scnu.campuswall.infrastructure.elasticsearch.dto;


/** ES 查询参数；after 是上一批最后消费的排序值。 */
public record PostSearchQueryRequestDTO(String keyword, String category, String author,
                                       Long offset, Integer limit, PostSearchCursorRequestDTO after) {
}
