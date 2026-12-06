package edu.scnu.campuswall.domain.profile.adapter.repository;

import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import java.util.Optional;
import java.util.List;
import java.util.function.UnaryOperator;

public interface IProfileRepository {
    Optional<ProfileEntity> find(String id);
    /** 用例事务内锁定并读取最新资料，资格判断不能使用旧的一致性快照。 */
    Optional<ProfileEntity> lock(String id);
    List<ProfileEntity> findAll(List<String> ids);
    ProfileEntity update(String id, UnaryOperator<ProfileEntity> change);
    String createSession(String userId);
    Optional<String> findSessionOwner(String token);
}
