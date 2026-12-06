package edu.scnu.campuswall.domain.profile.service.impl;

import edu.scnu.campuswall.domain.profile.service.IProfileService;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRepository;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import edu.scnu.campuswall.domain.post.service.IMediaService;

@Service
public class ProfileServiceImpl implements IProfileService {
    private final IProfileRepository profiles;

    private final IMediaService media;

    public ProfileServiceImpl(IProfileRepository profiles, IMediaService media) {
        this.profiles = profiles;
        this.media = media;
    }

    @Override
    public ProfileEntity get(String id) {
        return profiles.find(id).orElseThrow(ProfileServiceImpl::unauthenticated);
    }

    @Override
    public ProfileEntity lock(String id) {
        return profiles.lock(id).orElseThrow(ProfileServiceImpl::unauthenticated);
    }

    @Override
    public ProfileEntity update(String id, String nickname, String avatar) {
        if (avatar != null && !avatar.isEmpty()) media.requireOwner(avatar, id);
        return profiles.update(id, (ProfileEntity old) -> old.withDetails(nickname == null ? old.nickname() : nickname,
                avatar == null ? old.avatar() : avatar));
    }

    @Override
    public ProfileEntity verify(String id, String role, String sample, boolean accepted) {
        if (!"demo".equals(sample) || !accepted) {
            throw BusinessException.invalid("请选择测试身份和模拟凭证，并勾选联调说明");
        }
        return profiles.update(id, (ProfileEntity old) -> old.verifyAs(role));
    }

    @Override
    public Map<String, ProfileEntity> getMany(List<String> ids) {
        if (ids.isEmpty()) return Map.of();
        return profiles.findAll(ids).stream().collect(Collectors.toUnmodifiableMap(
                ProfileEntity::id, Function.identity()));
    }

    private static BusinessException unauthenticated() {
        return new BusinessException(BusinessException.Kind.UNAUTHENTICATED, "请重新选择测试身份");
    }
}
