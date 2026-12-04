package edu.scnu.campuswall.cases.community.impl;

import edu.scnu.campuswall.cases.community.IOwnPostCase;
import edu.scnu.campuswall.cases.community.IPostViewCase;
import edu.scnu.campuswall.cases.community.model.OwnPostView;
import edu.scnu.campuswall.cases.community.model.PostView;
import edu.scnu.campuswall.domain.post.service.IOwnPostService;
import edu.scnu.campuswall.domain.post.model.valobj.OwnPostRecordVO;
import edu.scnu.campuswall.domain.profile.service.IProfileService;
import edu.scnu.campuswall.types.paging.PageVO;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;

@Service
public class OwnPostCaseImpl implements IOwnPostCase {
    private final IOwnPostService posts;
    private final IPostViewCase views;
    private final IProfileService profiles;
    public OwnPostCaseImpl(IOwnPostService posts, IPostViewCase views, IProfileService profiles) {
        this.posts = posts;
        this.views = views;
        this.profiles = profiles;
    }
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageVO<OwnPostView> list(String user, int page, int size) {
        ProfileEntity author = profiles.get(user);
        author.requireActive();
        PageVO<OwnPostRecordVO> records = posts.list(user, page, size);
        PageVO<PostView> hydrated = views.page(new PageVO<>(records.items().stream().filter((OwnPostRecordVO item) -> "APPROVED".equals(item.status())).map(OwnPostRecordVO::post).toList(), records.hasMore()), user);
        Map<String, PostView> byId = hydrated.items().stream().collect(Collectors.toMap((PostView view) -> view.post().id(), Function.identity()));
        List<OwnPostView> result = records.items().stream().map((OwnPostRecordVO item) -> new OwnPostView("APPROVED".equals(item.status()) ? byId.get(item.post().id()) : new PostView(item.post(), author, new InteractionVO(0, 0, false, false), ""), item.status(), item.reason())).toList();
        return new PageVO<>(result, records.hasMore());
    }
}
