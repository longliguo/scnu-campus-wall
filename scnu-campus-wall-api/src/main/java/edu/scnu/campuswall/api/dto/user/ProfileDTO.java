package edu.scnu.campuswall.api.dto.user;

/**
 * 用户资料修改、身份认证和资料展示的契约分组，统一维护用户资料状态。
 * 本类仅组织相关 DTO 类型，不作为请求或响应实例，也不代表领域聚合。
 */
public final class ProfileDTO {
    private ProfileDTO() {
    }

    /**
     * 修改用户昵称和头像。
     */
    public record UpdateProfileRequestDTO(String nickname, String avatar) {
    }

    /**
     * 本地联调的模拟身份认证请求。
     */
    public record VerifyProfileRequestDTO(String role, String sample, Boolean accepted) {
    }

    /**
     * 用户资料展示数据。
     */
    public record ProfileResponseDTO(String id, String nickname, String avatar, String verification, String role) {
    }
}
