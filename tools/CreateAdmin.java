import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.logging.nologging.NoLoggingImpl;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.io.Console;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

/** 独立初始化工具，不进入正式运行源码或构建产物。 */
public final class CreateAdmin {
    private CreateAdmin() {}
    public static void main(String[] args) {
        Console console = System.console();
        if (console == null || args.length != 1) {
            System.err.println("请在交互终端中通过 tools/create-admin.ps1 运行。");
            System.exit(1);
        }
        char[] url = console.readPassword("数据库 JDBC 地址（隐藏输入）：");
        String dbUser = console.readLine("数据库登录名：");
        char[] dbPassword = console.readPassword("数据库密码：");
        String username = console.readLine("新管理员登录名（3–64 位字母、数字、点、横线或下划线）：");
        char[] password = console.readPassword("管理员密码（至少12字符，最多72字节）：");
        char[] confirmation = console.readPassword("再次输入管理员密码：");
        try {
            if (username == null || !username.matches("[a-zA-Z0-9_.-]{3,64}") || password == null
                    || password.length < 12 || new String(password).getBytes(StandardCharsets.UTF_8).length > 72
                    || !Arrays.equals(password, confirmation)) {
                throw new IllegalArgumentException();
            }
            if (!"CREATE".equals(console.readLine("将向目标数据库新增一个超级管理员账号。确认请输入 CREATE："))) return;
            UnpooledDataSource source = new UnpooledDataSource("com.mysql.cj.jdbc.Driver", new String(url), dbUser, new String(dbPassword));
            Configuration configuration = new Configuration(new Environment("admin-init", new JdbcTransactionFactory(), source));
            configuration.setLogImpl(NoLoggingImpl.class);
            try (InputStream input = Files.newInputStream(Path.of(args[0]))) {
                new XMLMapperBuilder(input, configuration, args[0], configuration.getSqlFragments()).parse();
            }
            try (SqlSession session = new SqlSessionFactoryBuilder().build(configuration).openSession()) {
                session.insert("AdminAccountInitialization.insertAccount", Map.of("id", UUID.randomUUID().toString(),
                        "username", username, "passwordHash", new BCryptPasswordEncoder(12).encode(new String(password))));
                session.commit();
            }
            console.printf("管理员账号已创建。\n");
        } catch (Exception failure) {
            System.err.println("创建失败：检查输入、账号是否重复、数据库连接及是否已完成迁移；为保护凭据不输出原始异常。");
            System.exit(1);
        } finally {
            if (url != null) Arrays.fill(url, '\0');
            if (dbPassword != null) Arrays.fill(dbPassword, '\0');
            if (password != null) Arrays.fill(password, '\0');
            if (confirmation != null) Arrays.fill(confirmation, '\0');
        }
    }
}
