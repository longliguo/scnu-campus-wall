package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRepository;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import edu.scnu.campuswall.infrastructure.dao.CampusIds;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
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
    private final CampusIds db;
    private final IProfileDao profiles;

    public MysqlProfileRepository(CampusIds db, IProfileDao profiles) {
        this.db = db;
        this.profiles = profiles;
    }

    @Override
    public Optional<ProfileEntity> find(String id) {
        return find(id, false);
    }

    private Optional<ProfileEntity> find(String id, boolean lock) {
        return Optional.ofNullable(profiles.findProfile(id, lock)).map(row ->
                new ProfileEntity((String) row.get("user_code"), (String) row.get("nickname"),
                        CampusIds.imageUrl((String) row.get("media_code")), (String) row.get("verification_status"),
                        Optional.ofNullable((String) row.get("campus_role")).orElse("")));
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
        profiles.createSession(db.userId(userId), DigestUtils.sha256(token));
        return token;
    }

    @Override
    public Optional<String> findSessionOwner(String token) {
        return Optional.ofNullable(profiles.findSessionOwner(DigestUtils.sha256(token)));
    }
}
