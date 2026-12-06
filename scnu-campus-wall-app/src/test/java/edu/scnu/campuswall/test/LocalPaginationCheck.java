package edu.scnu.campuswall.test;

import edu.scnu.campuswall.cases.community.IInteractionCase;
import edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.service.IAuditService;
import edu.scnu.campuswall.domain.post.model.entity.FeedbackEntity;
import edu.scnu.campuswall.domain.post.model.entity.ModerationContentEntity;
import edu.scnu.campuswall.domain.post.model.entity.ReportEntity;
import edu.scnu.campuswall.domain.post.service.IContentModerationService;
import edu.scnu.campuswall.domain.post.service.IFeedbackModerationService;
import edu.scnu.campuswall.domain.post.service.IFeedbackService;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.domain.post.service.IReportModerationService;
import edu.scnu.campuswall.domain.post.service.IReportService;
import edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity;
import edu.scnu.campuswall.domain.profile.service.IProfileModerationService;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.types.paging.NumberedPageVO;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.apache.commons.codec.digest.DigestUtils;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.context.ConfigurableApplicationContext;
import static org.junit.jupiter.api.Assertions.*;

/** 调用方事务最终回滚；六类列表各准备41条同时间专用记录并贯穿真实分页查询。 */
final class LocalPaginationCheck {
    private LocalPaginationCheck() { }

    static void run(ConfigurableApplicationContext context, String admin, String category) {
        SqlSessionTemplate sql = context.getBean(SqlSessionTemplate.class);
        String marker = "页检" + UUID.randomUUID().toString().substring(0, 8);
        Instant time = Instant.now();
        List<String> users = new ArrayList<String>();
        List<String> userIds = new ArrayList<String>();
        IProfileDao profiles = context.getBean(IProfileDao.class);
        for (int index = 0; index < 41; index++) {
            String user = "page_" + UUID.randomUUID();
            sql.insert("localAdminFixture.namedUser", Map.of("user", user, "name", marker + index, "time", time));
            users.add(user);
            userIds.add(profiles.getUserIdByCode(user));
        }
        String author = users.get(0);
        String visitor = users.get(1);
        IPostService posts = context.getBean(IPostService.class);
        IInteractionCase interactions = context.getBean(IInteractionCase.class);
        IReportService reporting = context.getBean(IReportService.class);
        IFeedbackService feedback = context.getBean(IFeedbackService.class);
        IReportModerationService reports = context.getBean(IReportModerationService.class);
        IFeedbackModerationService feedbackPages = context.getBean(IFeedbackModerationService.class);
        long reportBaseline = reports.listReportsPage(admin, "pending", 20, 1).total();
        long feedbackBaseline = feedbackPages.listPage(admin, "pending", 20, 1).total();
        List<String> postIds = new ArrayList<String>();
        List<String> commentIds = new ArrayList<String>();
        List<String> auditIds = new ArrayList<String>();
        List<String> reportIds = new ArrayList<String>();
        List<String> feedbackIds = new ArrayList<String>();
        for (int index = 0; index < 41; index++) {
            String text = marker + index;
            String post = posts.publish(author, category, text, List.of(), "", "").id();
            postIds.add(post);
            commentIds.add(interactions.comment(post, visitor, null, text, List.of()).id());
            assertTrue(reporting.report(post, visitor, "其他", text, List.of()));
            reportIds.add(sql.selectOne("localAdminFixture.getTestReportId", Map.of("post", post, "user", visitor)));
            feedback.feedback(visitor, text);
            feedbackIds.add(sql.selectOne("localAdminFixture.getTestFeedbackId", Map.of("content", text, "user", visitor)));
            String audit = UUID.randomUUID().toString();
            auditIds.add(audit);
            context.getBean(IAuditRepository.class).insert(new AuditEntity(audit, "PROFILE", author, text, "[]", "[]",
                    "PENDING", "", null, 3, DigestUtils.sha256Hex(UUID.randomUUID().toString()), time, time));
        }
        assertEquals(41, sql.update("localAdminFixture.tiePosts", Map.of("user", author, "time", time)));
        assertEquals(41, sql.update("localAdminFixture.tieComments", Map.of("user", visitor, "time", time)));
        assertEquals(41, sql.update("localAdminFixture.tieReports", Map.of("user", visitor, "time", time)));
        assertEquals(41, sql.update("localAdminFixture.tieFeedback", Map.of("user", visitor, "time", time)));
        IContentModerationService content = context.getBean(IContentModerationService.class);
        verify("帖子", 41, postIds, (Integer page) -> content.listPostsPage(admin, marker, 20, page), ModerationContentEntity::id);
        verify("评论", 41, commentIds, (Integer page) -> content.listCommentsPage(admin, marker, null, 20, page), ModerationContentEntity::id);
        verify("用户", 41, userIds, (Integer page) -> context.getBean(IProfileModerationService.class)
                .listUsersPage(admin, marker, 20, page), UserModerationEntity::id);
        verify("审核", 41, auditIds, (Integer page) -> context.getBean(IAuditService.class)
                .list(author, "PENDING", page, 20), AuditEntity::id);
        verify("举报", reportBaseline + 41, reportIds, (Integer page) -> reports.listReportsPage(admin, "pending", 20, page), ReportEntity::id);
        verify("反馈", feedbackBaseline + 41, feedbackIds, (Integer page) -> feedbackPages.listPage(admin, "pending", 20, page), FeedbackEntity::id);
        System.out.println("PASS：真实MySQL六类列表各41条同创建时间记录，20条分页、总数、末页、越界空页、ID次序及跨页无重复遗漏；调用方统一回滚");
    }

    private static <T> void verify(String name, long total, List<String> ownIds,
            Function<Integer, NumberedPageVO<T>> query, Function<T, String> id) {
        Set<String> own = new HashSet<String>(ownIds);
        assertEquals(41, own.size(), name + "专用记录数量");
        Set<String> seen = new HashSet<String>();
        List<String> ownOrder = new ArrayList<String>();
        int last = (int) ((total + 19) / 20);
        for (int page = 1; page <= last; page++) {
            NumberedPageVO<T> result = query.apply(page);
            assertEquals(total, result.total(), name + "总数");
            assertEquals(Math.min(20L, total - (page - 1L) * 20), result.items().size(), name + "每页数量");
            for (T item : result.items()) {
                String key = id.apply(item);
                assertTrue(seen.add(key), name + "跨页不得重复");
                if (own.contains(key)) ownOrder.add(key);
            }
        }
        assertEquals(total, seen.size(), name + "全页总数");
        assertEquals(ownIds.stream().sorted(Comparator.reverseOrder()).toList(), ownOrder, name + "同时间ID降序无遗漏");
        assertTrue(query.apply(last + 1).items().isEmpty(), name + "越界空页");
    }
}
