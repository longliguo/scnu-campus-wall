package edu.scnu.campuswall.cases.community;

import edu.scnu.campuswall.cases.community.model.OwnPostView;
import edu.scnu.campuswall.types.paging.PageVO;
public interface IOwnPostCase {
    PageVO<OwnPostView> list(String user, int page, int size);
}
