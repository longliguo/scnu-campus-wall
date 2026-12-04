package edu.scnu.campuswall.domain.post.service;

import edu.scnu.campuswall.domain.post.model.valobj.OwnPostRecordVO;
import edu.scnu.campuswall.types.paging.PageVO;
public interface IOwnPostService {
    PageVO<OwnPostRecordVO> list(String user, int page, int size);
}
