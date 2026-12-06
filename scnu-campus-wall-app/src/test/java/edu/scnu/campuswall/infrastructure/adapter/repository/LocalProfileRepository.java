package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRepository;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;

import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

public class LocalProfileRepository implements IProfileRepository, edu.scnu.campuswall.domain.profile.adapter.repository.IProfileModerationRepository {
    private final Map<String, ProfileEntity> profiles = new ConcurrentHashMap<>(Map.of(
            "student-a", new ProfileEntity("student-a", "南海同学 A", "", "unverified", ""),
            "student-b", new ProfileEntity("student-b", "南海同学 B", "", "unverified", "")));
    private final Map<String, String> sessions = new ConcurrentHashMap<>();

    @Override
    public Optional<ProfileEntity> find(String id) {
        return Optional.ofNullable(profiles.get(id));
    }

    @Override
    public synchronized Optional<ProfileEntity> lock(String id) {
        return find(id);
    }

    @Override
    public List<ProfileEntity> findAll(List<String> ids) {
        return ids.stream().distinct().map(this::find).flatMap(Optional::stream).toList();
    }

    @Override
    public ProfileEntity update(String id, UnaryOperator<ProfileEntity> change) {
        return profiles.computeIfPresent(id, (String key, ProfileEntity current) -> change.apply(current));
    }

    @Override
    public String createSession(String userId) {
        String token = UUID.randomUUID().toString();
        sessions.put(token, userId);
        return token;
    }

    @Override
    public Optional<String> findSessionOwner(String token) {
        return Optional.ofNullable(sessions.get(token));
    }

    /** 注销测试必须移除身份和凭据，不能由无状态替身假装成功。 */
    public void removeIdentity(String user) {
        profiles.remove(user);
        sessions.entrySet().removeIf((Map.Entry<String, String> entry) -> entry.getValue().equals(user));
    }
    @Override
    public edu.scnu.campuswall.types.paging.PageVO<edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity> listUsers(
            String keyword, int size, edu.scnu.campuswall.types.paging.PagePositionVO cursor) {
        return edu.scnu.campuswall.test.support.MemoryPagination.seek(profiles.values().stream()
                .filter((ProfileEntity user) -> user.nickname().contains(keyword) || user.id().contains(keyword))
                .map((ProfileEntity user) -> new edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity(
                        user.id(), user.id(), user.nickname(), user.banned(), java.time.Instant.EPOCH)), cursor, 1, size,
                (edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity user) ->
                        new edu.scnu.campuswall.types.paging.PagePositionVO(0, 0, user.createdAt(), user.id()));
    }
    @Override
    public boolean setBanned(String code, boolean banned) {
        if (!profiles.containsKey(code)) return false;
        profiles.computeIfPresent(code, (String key, ProfileEntity old) -> new ProfileEntity(
                old.id(), old.nickname(), old.avatar(), old.verification(), old.role(), banned));
        if (banned) sessions.entrySet().removeIf((Map.Entry<String, String> entry) -> entry.getValue().equals(code));
        return true;
    }
    @Override
    public edu.scnu.campuswall.types.paging.NumberedPageVO<edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity> listUsersPage(
            String keyword, int size, int page) {
        return edu.scnu.campuswall.test.support.MemoryPagination.numbered(profiles.values().stream()
                .filter((ProfileEntity user) -> user.nickname().contains(keyword) || user.id().contains(keyword))
                .map((ProfileEntity user) -> new edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity(
                        user.id(), user.id(), user.nickname(), user.banned(), java.time.Instant.EPOCH)), page, size,
                (edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity user) ->
                        new edu.scnu.campuswall.types.paging.PagePositionVO(0, 0, user.createdAt(), user.id()));
    }
}
