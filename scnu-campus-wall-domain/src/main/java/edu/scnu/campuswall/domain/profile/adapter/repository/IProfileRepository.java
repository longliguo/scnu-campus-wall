package edu.scnu.campuswall.domain.profile.adapter.repository;

import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import java.util.Optional;
import java.util.function.UnaryOperator;

public interface IProfileRepository {
    Optional<ProfileEntity> find(String id);
    ProfileEntity update(String id, UnaryOperator<ProfileEntity> change);
    String createSession(String userId);
    Optional<String> findSessionOwner(String token);
}
