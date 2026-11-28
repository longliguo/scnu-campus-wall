package edu.scnu.campuswall.domain.profile.service;

/** 测试会话的创建与身份解析，不依赖 HTTP 认证头格式。 */
public interface ISessionService {
    String login(String account);
    String requireUser(String token);
}
