package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRepository;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import edu.scnu.campuswall.infrastructure.dao.CampusJdbc;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

@Repository
@Profile("local")
public class MysqlProfileRepository implements IProfileRepository {
    private static final String PROFILE = """
            SELECT u.user_code, u.nickname, u.verification_status, u.campus_role, m.media_code
            FROM campus_user u LEFT JOIN media_object m ON m.id = u.avatar_media_id
            WHERE u.user_code = ?
            """;
    private final CampusJdbc db;

    public MysqlProfileRepository(CampusJdbc db) {
        this.db = db;
    }

    @Override
    public Optional<ProfileEntity> find(String id) {
        return find(id, false);
    }

    private Optional<ProfileEntity> find(String id, boolean lock) {
        return db.sql(PROFILE + (lock ? " FOR UPDATE OF u" : ""), id).query((rs, row) ->
                new ProfileEntity(rs.getString("user_code"), rs.getString("nickname"),
                        CampusJdbc.imageUrl(rs.getString("media_code")), rs.getString("verification_status"),
                        Optional.ofNullable(rs.getString("campus_role")).orElse(""))).optional();
    }

    @Override
    @Transactional
    public ProfileEntity update(String id, UnaryOperator<ProfileEntity> change) {
        var profile = change.apply(find(id, true).orElseThrow());
        db.sql("""
                UPDATE campus_user SET nickname = ?, avatar_media_id = ?, verification_status = ?, campus_role = ?
                WHERE user_code = ?
                """, profile.nickname(), db.mediaId(profile.avatar()), profile.verification(),
                profile.role().isEmpty() ? null : profile.role(), id).update();
        return profile;
    }

    @Override
    public String createSession(String userId) {
        String token = UUID.randomUUID().toString();
        db.sql("""
                INSERT INTO user_session (user_id, token_hash, expires_at)
                VALUES (?, ?, UTC_TIMESTAMP(6) + INTERVAL 30 DAY)
                """, db.userId(userId), DigestUtils.sha256(token)).update();
        return token;
    }

    @Override
    public Optional<String> findSessionOwner(String token) {
        return db.sql("""
                SELECT u.user_code FROM user_session s JOIN campus_user u ON u.id = s.user_id
                WHERE s.token_hash = ? AND s.expires_at > UTC_TIMESTAMP(6)
                """, DigestUtils.sha256(token)).query(String.class).optional();
    }
}
