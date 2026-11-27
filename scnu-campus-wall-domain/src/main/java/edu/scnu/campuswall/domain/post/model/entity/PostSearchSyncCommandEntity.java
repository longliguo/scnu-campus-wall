package edu.scnu.campuswall.domain.post.model.entity;

/** 将任务与本次读取到的帖子当前状态关联。 */
public record PostSearchSyncCommandEntity(Long taskId, PostSearchDocumentEntity document) {
}
