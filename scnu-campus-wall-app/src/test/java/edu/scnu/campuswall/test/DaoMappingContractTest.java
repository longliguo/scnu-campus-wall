package edu.scnu.campuswall.test;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DaoMappingContractTest {
    private static final String DAO_PACKAGE = "edu.scnu.campuswall.infrastructure.dao.";
    private static final Set<String> DAO_NAMES = Set.of("IChatDao", "IProfileDao", "IUserSessionDao", "IPostDao", "IMediaDao",
            "IInteractionDao", "IReportDao", "IFeedbackDao", "ICategoryDao", "INotificationDao", "ITaskDao", "IPostSearchDocumentDao", "IPostRemovalDao", "IAdminAccountDao", "IAuditDao", "IAuditPolicyDao", "ISystemConfigDao");

    @Test
    void daoReturnsOnlyTableObjectsOrScalars() throws Exception {
        for (String name : DAO_NAMES) {
            for (Method method : Class.forName(DAO_PACKAGE + name).getDeclaredMethods()) {
                java.lang.reflect.Type type = method.getGenericReturnType();
                if (type instanceof java.lang.reflect.ParameterizedType collection) {
                    assertEquals(java.util.List.class, collection.getRawType(), method.toGenericString());
                    type = collection.getActualTypeArguments()[0];
                }
                assertInstanceOf(Class.class, type, method.toGenericString());
                Class<?> result = (Class<?>) type;
                boolean scalar = result.isPrimitive() || result == String.class || result == Boolean.class
                        || Number.class.isAssignableFrom(result) || result == byte[].class;
                assertTrue(scalar || result.getPackageName().equals(DAO_PACKAGE + "po")
                        && result.getSimpleName().endsWith("PO"), method.toGenericString());
            }
        }
    }

    @Test
    void everyDaoMethodHasExactlyOneMatchingStatementAndDataOperationName() throws Exception {
        Configuration configuration = configuration();
        Set<String> expectedStatements = new HashSet<String>();
        for (String name : DAO_NAMES) {
            Class<?> dao = Class.forName(DAO_PACKAGE + name);
            for (Method method : dao.getDeclaredMethods()) {
                String statement = dao.getName() + "." + method.getName();
                assertTrue(method.getName().matches("(get|list|count|insert|update|delete)[A-Z].*"), statement);
                assertTrue(configuration.hasStatement(statement, false), statement);
                String command = configuration.getMappedStatement(statement).getSqlCommandType().name();
                if (method.getName().startsWith("get") || method.getName().startsWith("list")
                        || method.getName().startsWith("count")) {
                    assertEquals("SELECT", command, statement);
                } else {
                    assertTrue(command.equals("INSERT") && method.getName().startsWith("insert")
                            || command.equals("UPDATE") && method.getName().startsWith("update")
                            || command.equals("DELETE") && method.getName().startsWith("delete"), statement);
                }
                Set<String> parameterNames = new HashSet<String>();
                for (Parameter parameter : method.getParameters()) {
                    Param annotation = parameter.getAnnotation(Param.class);
                    assertNotNull(annotation, statement);
                    assertTrue(parameterNames.add(annotation.value()), statement);
                }
                expectedStatements.add(statement);
            }
        }
        Set<String> actualStatements = new HashSet<String>();
        for (String statement : configuration.getMappedStatementNames()) {
            if (statement.startsWith(DAO_PACKAGE)) {
                actualStatements.add(statement);
            }
        }
        assertEquals(expectedStatements, actualStatements);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "IProfileDao.getUserIdByCode | SELECT id FROM campus_user WHERE is_deleted = 0 AND user_code = ? FOR SHARE | code",
            "IMediaDao.getReadyMediaIdByCode | SELECT id FROM media_object WHERE media_code = ? AND status = 'ready' | code",
            "IUserSessionDao.insertSession | INSERT INTO user_session (user_id, token_hash, expires_at) VALUES (?, ?, UTC_TIMESTAMP(6) + INTERVAL 30 DAY) | userId tokenHash",
            "IUserSessionDao.getSessionOwnerByTokenHash | SELECT u.user_code FROM user_session s JOIN campus_user u ON u.id = s.user_id WHERE s.token_hash = ? AND s.expires_at > UTC_TIMESTAMP(6) | tokenHash",
            "IReportDao.insertReport | INSERT INTO post_report (id, post_id, reporter_id, reason_type, reason) VALUES (?, ?, ?, ?, ?) | id postId userId type reason",
            "IReportDao.insertReportMedia | INSERT INTO report_media (report_id, position_no, media_id) VALUES (?, ?, ?) | reportId position mediaId",
            "IFeedbackDao.insertFeedback | INSERT INTO feedback (user_id, content) VALUES (?, ?) | userId content"
    })
    void movedStatementsPreserveSqlAndParameterOrder(String statement, String expectedSql, String parameters)
            throws Exception {
        BoundSql sql = configuration().getMappedStatement(DAO_PACKAGE + statement).getBoundSql(null);
        assertEquals(expectedSql, sql.getSql().replaceAll("\\s+", " ").strip());
        assertEquals(Arrays.asList(parameters.split(" ")),
                sql.getParameterMappings().stream().map(ParameterMapping::getProperty).toList());
    }

    private Configuration configuration() throws Exception {
        Configuration configuration = new Configuration();
        Resource[] resources = new PathMatchingResourcePatternResolver()
                .getResources("classpath*:mybatis/mapper/*Mapper.xml");
        for (Resource resource : resources) {
            try (InputStream input = resource.getInputStream()) {
                new XMLMapperBuilder(input, configuration, resource.getDescription(), configuration.getSqlFragments()).parse();
            }
        }
        assertEquals(DAO_NAMES.size(), resources.length, "每个 DAO 对应一个 XML，迁移后不应加载旧资源");
        return configuration;
    }
}
