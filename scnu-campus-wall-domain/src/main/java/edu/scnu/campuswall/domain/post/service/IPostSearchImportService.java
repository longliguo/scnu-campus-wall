package edu.scnu.campuswall.domain.post.service;

import edu.scnu.campuswall.domain.post.model.valobj.PostSearchImportPageVO;

/** 分批导入当前帖子，不创建任务或改变已有任务状态。 */
public interface IPostSearchImportService {
    String upperBound();
    Long lastTaskId();
    PostSearchImportPageVO importPage(String afterId, String upperId);
    PostSearchImportPageVO importChanges(Long afterId);
}
