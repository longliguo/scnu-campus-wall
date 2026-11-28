package edu.scnu.campuswall.domain.post.model.entity;

/** 等待执行的帖子搜索同步任务；通用持久化记录在仓储内部转换。 */
public record PostSearchSyncTaskEntity(Long id, String postId) {
}
