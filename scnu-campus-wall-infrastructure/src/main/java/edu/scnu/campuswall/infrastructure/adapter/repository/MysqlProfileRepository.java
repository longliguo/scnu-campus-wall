package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRepository;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IUserSessionDao;
import edu.scnu.campuswall.infrastructure.dao.po.MediaPO;
import java.util.Map;
import java.util.HashMap;
import org.apache.commons.codec.digest.DigestUtils;
import edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

@Repository
public class MysqlProfileRepository implements IProfileRepository, edu.scnu.campuswall.domain.profile.adapter.repository.IProfileModerationRepository {
    private final IMediaDao mediaIds;
    private final IProfileDao profiles;
    private final IUserSessionDao sessions;

    public MysqlProfileRepository(IMediaDao mediaIds, IProfileDao profiles, IUserSessionDao sessions) {
        this.mediaIds = mediaIds;
        this.profiles = profiles;
        this.sessions = sessions;
    }

    @Override
    public Optional<ProfileEntity> find(String id) {
        return find(id, false);
    }

    @Override
    public Optional<ProfileEntity> lock(String id) {
        return find(id, true);
    }

    private Optional<ProfileEntity> find(String id, boolean lock) {
        return Optional.ofNullable(profiles.getProfileByCode(id, lock))
                .map((CampusUserPO row) -> toProfiles(List.of(row)).get(0));
    }

    @Override
    public List<ProfileEntity> findAll(List<String> ids) {
        if (ids.isEmpty()) return List.of();
        return toProfiles(profiles.listProfilesByCodes(ids));
    }

    private List<ProfileEntity> toProfiles(List<CampusUserPO> rows) {
        List<String> avatarIds = rows.stream().map(CampusUserPO::getAvatarMediaId).filter(Objects::nonNull).distinct().toList();
        Map<String, String> avatars = new HashMap<String, String>();
        if (!avatarIds.isEmpty()) {
            for (MediaPO media : mediaIds.listMediaByIds(avatarIds)) avatars.put(media.getId(), media.getMediaCode());
        }
        return rows.stream().map((CampusUserPO row) -> new ProfileEntity(row.getUserCode(), row.getNickname(),
                avatars.getOrDefault(row.getAvatarMediaId(), ""), row.getVerificationStatus(),
                Objects.requireNonNullElse(row.getCampusRole(), ""), Boolean.TRUE.equals(row.getBanned()))).toList();
    }

    @Override
    @Transactional
    public ProfileEntity update(String id, UnaryOperator<ProfileEntity> change) {
        ProfileEntity profile = change.apply(find(id, true).orElseThrow());
        CampusUserPO row = new CampusUserPO();
        row.setUserCode(id);
        row.setNickname(profile.nickname());
        row.setAvatarMediaId(profile.avatar().isEmpty() ? null
                : java.util.Objects.requireNonNull(mediaIds.getReadyMediaIdByCode(profile.avatar())));
        row.setVerificationStatus(profile.verification());
        row.setCampusRole(profile.role().isEmpty() ? null : profile.role());
        profiles.updateProfile(row);
        return profile;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public String createSession(String userId) {
        edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity current = find(userId, true).orElseThrow();
        current.requireActive();
        String token = UUID.randomUUID().toString();
        sessions.insertSession(java.util.Objects.requireNonNull(profiles.getUserIdByCode(userId)), DigestUtils.sha256(token));
        return token;
    }

    @Override
    public Optional<String> findSessionOwner(String token) {
        return Optional.ofNullable(sessions.getSessionOwnerByTokenHash(DigestUtils.sha256(token)));
    }

    @Override
    public edu.scnu.campuswall.types.paging.PageVO<edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity> listUsers(
            String keyword, int size, edu.scnu.campuswall.types.paging.PagePositionVO cursor) {
        List<CampusUserPO> rows = profiles.listUsersForModeration(keyword, size + 1, cursor);
        boolean more = rows.size() > size;
        List<edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity> items = rows.stream().limit(size)
                .map((CampusUserPO row) -> new edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity(
                        row.getId(), row.getUserCode(), row.getNickname(), Boolean.TRUE.equals(row.getBanned()), row.getCreateTime())).toList();
        edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity last = items.isEmpty() ? null : items.get(items.size() - 1);
        return new edu.scnu.campuswall.types.paging.PageVO<>(items, more, more ?
                new edu.scnu.campuswall.types.paging.PagePositionVO(0, 0, last.createdAt(), last.id()) : null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setBanned(String userCode, boolean banned) {
        CampusUserPO row = profiles.getProfileByCode(userCode, true);
        if (row == null) return false;
        profiles.updateUserBanned(userCode, banned);
        if (banned) sessions.deleteSessionsByUserId(row.getId());
        return true;
    }
    @Override
    public edu.scnu.campuswall.types.paging.NumberedPageVO<edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity> listUsersPage(
            String keyword, int size, int page) {
        long total = profiles.countUsersForModeration(keyword);
        if (total == 0) return new edu.scnu.campuswall.types.paging.NumberedPageVO<>(List.of(), 0);
        List<CampusUserPO> rows = profiles.listUsersForModerationPage(keyword, size, edu.scnu.campuswall.types.paging.Pagination.offset(page, size));
        List<edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity> items = rows.stream().limit(size)
                .map((CampusUserPO row) -> new edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity(
                        row.getId(), row.getUserCode(), row.getNickname(), Boolean.TRUE.equals(row.getBanned()), row.getCreateTime())).toList();
        return new edu.scnu.campuswall.types.paging.NumberedPageVO<>(items, total);
    }
}
