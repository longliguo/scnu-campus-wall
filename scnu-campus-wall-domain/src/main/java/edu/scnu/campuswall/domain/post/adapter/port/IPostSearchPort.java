package edu.scnu.campuswall.domain.post.adapter.port;

import edu.scnu.campuswall.domain.post.model.entity.PostSearchSyncCommandEntity;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchSyncResultVO;

import java.util.List;
import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchHitEntity;

/** 帖子搜索引擎出站接口。 */
public interface IPostSearchPort {
    List<PostSearchSyncResultVO> write(List<PostSearchSyncCommandEntity> commands);

    List<PostSearchHitEntity> search(String keyword, String category, String author,
                                     long offset, int limit, PageCursor cursor);
}
