package edu.scnu.campuswall.domain.post.model.valobj;

/** 单条同步任务的结果，错误原因为不含远端原文的简短摘要。 */
public record PostSearchSyncResultVO(Long taskId, Boolean success, String errorReason) {
}
