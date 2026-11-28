package edu.scnu.campuswall.domain.profile.service.impl;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRepository;
import edu.scnu.campuswall.domain.profile.service.ISessionService;
import org.springframework.stereotype.Service;
import java.util.Set;

@Service
public class SessionServiceImpl implements ISessionService {
    private final IProfileRepository profiles;
    public SessionServiceImpl(IProfileRepository profiles) { this.profiles = profiles; }

    @Override
    public String login(String account) {
        if (account == null || !Set.of("student-a", "student-b").contains(account) || profiles.find(account).isEmpty()) {
            throw BusinessException.invalid("请选择已预置的测试身份");
        }
        return profiles.createSession(account);
    }

    @Override
    public String requireUser(String token) {
        return profiles.findSessionOwner(token).orElseThrow(() ->
                new BusinessException(BusinessException.Kind.UNAUTHENTICATED, "请重新选择测试身份"));
    }
}
