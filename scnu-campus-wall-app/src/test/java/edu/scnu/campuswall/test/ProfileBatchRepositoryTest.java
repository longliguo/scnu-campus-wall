package edu.scnu.campuswall.test;

import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlProfileRepository;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IUserSessionDao;
import edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import java.io.InputStream;
import java.util.List;
import edu.scnu.campuswall.infrastructure.dao.po.MediaPO;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProfileBatchRepositoryTest {
    @Test
    void batchReadsUsersAndAvatarsSeparatelyAndAssemblesProfiles() {
        IProfileDao dao = mock(IProfileDao.class);
        IMediaDao media = mock(IMediaDao.class);
        MysqlProfileRepository repository = new MysqlProfileRepository(media, dao,
                mock(IUserSessionDao.class));
        assertTrue(repository.findAll(List.of()).isEmpty());
        verifyNoInteractions(dao);
        when(dao.listProfilesByCodes(List.of("a", "b"))).thenReturn(List.of(
                user("a", "同学甲", "unverified", null, null),
                user("b", "同学乙", "verified", "student", "avatar-id")));
        MediaPO avatar = new MediaPO();
        avatar.setId("avatar-id");
        avatar.setMediaCode("media-code");
        when(media.listMediaByIds(List.of("avatar-id"))).thenReturn(List.of(avatar));
        List<ProfileEntity> result = repository.findAll(List.of("a", "b"));
        assertEquals("", result.get(0).avatar());
        assertEquals("", result.get(0).role());
        assertEquals("media-code", result.get(1).avatar());
        verify(dao).listProfilesByCodes(List.of("a", "b"));
        verifyNoMoreInteractions(dao);
        verify(media).listMediaByIds(List.of("avatar-id"));
        verifyNoMoreInteractions(media);
    }

    @Test
    void profileBatchSqlBindsEveryCodeAndReturnsTypedPersistenceModel() throws Exception {
        Configuration configuration = new Configuration();
        String resource = "mybatis/mapper/ProfileMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(input);
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        String statement = IProfileDao.class.getName() + ".listProfilesByCodes";
        BoundSql sql = configuration.getMappedStatement(statement).getBoundSql(Map.of("codes", List.of("a", "b")));
        assertEquals(2, sql.getParameterMappings().size());
        for (ParameterMapping parameter : sql.getParameterMappings()) {
            assertTrue(parameter.getProperty().startsWith("__frch_code_"));
        }
        assertEquals(CampusUserPO.class, configuration.getMappedStatement(statement).getResultMaps().get(0).getType());
        assertEquals(List.of("id", "user_code", "nickname", "avatar_media_id", "verification_status", "campus_role", "is_deleted", "is_banned", "create_time", "update_time"),
                configuration.getResultMap(IProfileDao.class.getName() + ".campus_userTableRow")
                        .getResultMappings().stream().map(org.apache.ibatis.mapping.ResultMapping::getColumn).toList());
    }
    private static CampusUserPO user(String code, String nickname, String status, String role, String avatarId) {
        CampusUserPO row = new CampusUserPO();
        row.setUserCode(code);
        row.setNickname(nickname);
        row.setVerificationStatus(status);
        row.setCampusRole(role);
        row.setAvatarMediaId(avatarId);
        return row;
    }
}
