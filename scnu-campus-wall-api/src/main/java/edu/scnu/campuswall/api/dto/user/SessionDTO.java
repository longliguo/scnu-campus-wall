package edu.scnu.campuswall.api.dto.user;

/**
 * 登录请求和会话结果的契约分组，表达建立会话的输入与输出，独立于用户资料维护。
 * 本类仅组织相关 DTO 类型，不作为请求或响应实例，也不代表领域聚合。
 */
public final class SessionDTO {
    private SessionDTO() {
    }

    /**
     * 本地联调登录请求。
     */
    public record LoginRequestDTO(String account) {
    }

    /**
     * 登录会话结果。
     */
    public record LoginResponseDTO(String token) {
    }
}
