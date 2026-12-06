package edu.scnu.campuswall.test.support;

import edu.scnu.campuswall.domain.admin.adapter.repository.IAdminAccountRepository;
import edu.scnu.campuswall.domain.admin.model.entity.AdminAccountEntity;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.entity.ReportCommandEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryVO;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalPostRepository;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalInteractionRepository;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalReportRepository;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static org.mockito.Mockito.when;

/** 仅测试类路径可运行；浏览器验证不访问真实数据库或真实用户数据。 */
public final class AdminBrowserServer {
    private AdminBrowserServer() {}
    public static void main(String[] args) throws Exception {
        String password = System.getenv("ADMIN_TEST_PASSWORD");
        if (password == null || password.isBlank()) throw new IllegalStateException("请通过环境变量设置测试密码");
        ConfigurableApplicationContext context = new SpringApplicationBuilder(MemoryTestApplication.class)
                .run("--server.port=" + System.getenv().getOrDefault("ADMIN_TEST_API_PORT", "8091"),
                        "--server.address=127.0.0.1", "--logging.level.root=WARN");
        IAdminAccountRepository accounts = context.getBean(IAdminAccountRepository.class);
        AdminAccountEntity admin = new AdminAccountEntity("admin-id", "operator", context.getBean(PasswordEncoder.class).encode(password));
        when(accounts.findByUsername("operator")).thenReturn(Optional.of(admin));
        when(accounts.findById("admin-id")).thenReturn(Optional.of(admin));
        LocalPostRepository posts = context.getBean(LocalPostRepository.class);
        String reportPost = null;
        Instant now = Instant.now();
        for (int index = 0; index < 45; index++) {
            String id = UUID.randomUUID().toString();
            posts.insert(new PostAggregate(id, "student-a", new CategoryVO("life", "分享生活", true),
                    index == 0 ? "<img src=x onerror=\"window.__adminXss=true\">" : "浏览器验证帖子 " + index,
                    List.of(), "", "", false, 0, now.minusSeconds(index), 0, false));
            if (index == 1) reportPost = id;
        }
        LocalInteractionRepository comments = context.getBean(LocalInteractionRepository.class);
        comments.insertComment(CommentEntity.create(reportPost, "student-b", null, null, "浏览器评论一", List.of()));
        comments.insertComment(CommentEntity.create(reportPost, "student-b", null, null, "浏览器评论二", List.of()));
        context.getBean(LocalReportRepository.class).insert(new ReportCommandEntity(reportPost, "student-b", "其他", "浏览器验证举报", List.of()));
        for (int index = 0; index < 45; index++) {
            context.getBean(edu.scnu.campuswall.infrastructure.adapter.repository.LocalFeedbackRepository.class)
                    .insertFeedback("student-a", "浏览器反馈 " + index);
        }
        System.out.println("管理端浏览器测试服务已就绪（仅虚构数据）");
        if ("true".equals(System.getenv("ADMIN_RUN_BROWSER_SUITE"))) {
            try {
                int port = ((org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext) context)
                        .getWebServer().getPort();
                AdminBrowserRunner.run(port, "operator", password,
                        List.of("test/admin.browser.mjs", "test/audit.browser.mjs", "test/lists.browser.mjs"));
            } finally {
                context.close();
            }
        }
    }
}
