package edu.scnu.campuswall.trigger.http;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.domain.profile.service.ISessionService;
import org.springframework.stereotype.Component;

/** HTTP Bearer 协议适配。 */
@Component
public class HttpSession {
    private final ISessionService sessions;
    public HttpSession(ISessionService sessions) { this.sessions = sessions; }

    public String requireUser(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new BusinessException(BusinessException.Kind.UNAUTHENTICATED, "请重新选择测试身份");
        }
        return sessions.requireUser(authorization.substring(7));
    }

    public String login(String account) { return sessions.login(account); }
}
