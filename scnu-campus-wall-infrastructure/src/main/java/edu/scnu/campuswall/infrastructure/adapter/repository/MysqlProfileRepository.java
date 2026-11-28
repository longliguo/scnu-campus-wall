package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRepository;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import edu.scnu.campuswall.infrastructure.dao.CampusIds;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IUserSessionDao;
import edu.scnu.campuswall.infrastructure.dao.po.ProfilePO;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

@Repository
public class MysqlProfileRepository implements IProfileRepository {
    private final CampusIds db;
    private final IProfileDao profiles;
    private final IUserSessionDao sessions;

    public MysqlProfileRepository(CampusIds db, IProfileDao profiles, IUserSessionDao sessions) {
        this.db = db;
        this.profiles = profiles;
        this.sessions = sessions;
    }

    @Override
    public Optional<ProfileEntity> find(String id) {
        return find(id, false);
    }

    private Optional<ProfileEntity> find(String id, boolean lock) {
        return Optional.ofNullable(profiles.getProfileByCode(id, lock)).map(this::toProfile);
    }

    @Override
    public List<ProfileEntity> findAll(List<String> ids) {
        if (ids.isEmpty()) return List.of();
        return profiles.listProfilesByCodes(ids).stream().map(this::toProfile).toList();
    }

    private ProfileEntity toProfile(ProfilePO row) {
        return new ProfileEntity(row.userCode(), row.nickname(),
                Objects.requireNonNullElse(row.mediaCode(), ""), row.verificationStatus(),
                Objects.requireNonNullElse(row.campusRole(), ""));
    }

    @Override
    @Transactional
    public ProfileEntity update(String id, UnaryOperator<ProfileEntity> change) {
        ProfileEntity profile = change.apply(find(id, true).orElseThrow());
        profiles.updateProfile(id, profile.nickname(), db.mediaId(profile.avatar()), profile.verification(),
                profile.role().isEmpty() ? null : profile.role());
        return profile;
    }

    @Override
    public String createSession(String userId) {
        String token = UUID.randomUUID().toString();
        sessions.insertSession(db.userId(userId), DigestUtils.sha256(token));
        return token;
    }

    @Override
    public Optional<String> findSessionOwner(String token) {
        return Optional.ofNullable(sessions.getSessionOwnerByTokenHash(DigestUtils.sha256(token)));
    }
}
