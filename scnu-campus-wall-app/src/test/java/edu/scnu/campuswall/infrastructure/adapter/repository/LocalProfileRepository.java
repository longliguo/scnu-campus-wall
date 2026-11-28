package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRepository;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;

import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

public class LocalProfileRepository implements IProfileRepository {
    private final Map<String, ProfileEntity> profiles = new ConcurrentHashMap<>(Map.of(
            "student-a", new ProfileEntity("student-a", "南海同学 A", "", "unverified", ""),
            "student-b", new ProfileEntity("student-b", "南海同学 B", "", "unverified", "")));
    private final Map<String, String> sessions = new ConcurrentHashMap<>();

    @Override
    public Optional<ProfileEntity> find(String id) {
        return Optional.ofNullable(profiles.get(id));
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
}
