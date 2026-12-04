package edu.scnu.campuswall.trigger.http.user;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.domain.profile.service.ISessionService;
import org.springframework.stereotype.Component;

/** HTTP Bearer 协议适配。 */
@Component
public class BearerTokenHttpResolver {
    private final ISessionService sessions;
    public BearerTokenHttpResolver(ISessionService sessions) { this.sessions = sessions; }

    public String requireUser(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new BusinessException(BusinessException.Kind.UNAUTHENTICATED, "请重新选择测试身份");
        }
        return sessions.requireUser(authorization.substring(7));
    }

}
