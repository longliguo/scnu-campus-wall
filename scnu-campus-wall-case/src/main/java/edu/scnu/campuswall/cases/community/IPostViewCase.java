package edu.scnu.campuswall.cases.community;

import edu.scnu.campuswall.cases.community.model.PostView;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;

public interface IPostViewCase {
    PageVO<PostView> page(PageVO<PostAggregate> source, String viewer);
    PostView detail(PostAggregate post, String viewer, boolean showContact);
}
