package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRepository;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

@Repository
@Profile("test-memory")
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
    public ProfileEntity update(String id, UnaryOperator<ProfileEntity> change) {
        return profiles.computeIfPresent(id, (key, current) -> change.apply(current));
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
