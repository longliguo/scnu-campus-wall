package edu.scnu.campuswall.domain.post.service;

/** 处理一批待同步的帖子任务。 */
public interface IPostSearchSyncService {
    void syncPendingTasks();
}
