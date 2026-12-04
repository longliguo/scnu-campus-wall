package edu.scnu.campuswall.domain.post.adapter.repository;

import edu.scnu.campuswall.domain.post.model.valobj.OwnPostRecordVO;
import edu.scnu.campuswall.types.paging.PageVO;
public interface IOwnPostRepository {
    PageVO<OwnPostRecordVO> list(String user, int page, int size);
}
