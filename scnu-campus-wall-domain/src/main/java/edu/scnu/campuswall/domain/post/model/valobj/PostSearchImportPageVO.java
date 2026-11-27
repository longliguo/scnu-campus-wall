package edu.scnu.campuswall.domain.post.model.valobj;

/** 一批全量或变化补齐的进度，只在整批确认成功后返回。 */
public record PostSearchImportPageVO(String lastPostId, Long lastTaskId, Integer count) {
}
