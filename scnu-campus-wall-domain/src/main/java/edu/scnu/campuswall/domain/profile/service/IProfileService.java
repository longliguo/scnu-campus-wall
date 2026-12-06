package edu.scnu.campuswall.domain.profile.service;

import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import java.util.List;
import java.util.Map;

/** Profile 领域能力契约。 */
public interface IProfileService {
    ProfileEntity get(String id);
    ProfileEntity lock(String id);
    ProfileEntity update(String id, String nickname, String avatar);
    ProfileEntity verify(String id, String role, String sample, boolean accepted);
    Map<String, ProfileEntity> getMany(List<String> ids);
}
