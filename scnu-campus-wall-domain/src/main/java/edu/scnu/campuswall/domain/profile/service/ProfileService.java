package edu.scnu.campuswall.domain.profile.service;

import edu.scnu.campuswall.domain.community.model.CommunityException;
import edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRepository;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.Set;

@Service
@Profile({"local", "test-memory"})
public class ProfileService {
    private static final Set<String> ROLES = Set.of("student", "freshman", "alumni");
    private final IProfileRepository profiles;

    public ProfileService(IProfileRepository profiles) {
        this.profiles = profiles;
    }

    public String login(String account) {
        if (account == null || !Set.of("student-a", "student-b").contains(account) || profiles.find(account).isEmpty()) {
            throw CommunityException.invalid("请选择已预置的测试身份");
        }
        return profiles.createSession(account);
    }

    public String requireUser(String authorization) {
        if (authorization != null && authorization.startsWith("Bearer ")) {
            return profiles.findSessionOwner(authorization.substring(7)).orElseThrow(ProfileService::unauthenticated);
        }
        throw unauthenticated();
    }

    public ProfileEntity get(String id) {
        return profiles.find(id).orElseThrow(ProfileService::unauthenticated);
    }

    public ProfileEntity update(String id, String nickname, String avatar) {
        String name = nickname == null ? null : nickname.strip();
        if (name != null && (name.isBlank() || name.length() > 24)) {
            throw CommunityException.invalid("昵称应为 1 至 24 个字符");
        }
        if (avatar != null && !avatar.isEmpty() && !avatar.matches("/api/v1/media/[0-9a-f-]{36}")) {
            throw CommunityException.invalid("请选择本地上传的头像");
        }
        return profiles.update(id, old -> old.withDetails(name == null ? old.nickname() : name,
                avatar == null ? old.avatar() : avatar));
    }

    public ProfileEntity verify(String id, String role, String sample, boolean accepted) {
        if (role == null || !ROLES.contains(role) || !"demo".equals(sample) || !accepted) {
            throw CommunityException.invalid("请选择测试身份和模拟凭证，并勾选联调说明");
        }
        return profiles.update(id, old -> old.verifyAs(role));
    }

    private static CommunityException unauthenticated() {
        return new CommunityException(CommunityException.Kind.UNAUTHENTICATED, "请重新选择测试身份");
    }
}
