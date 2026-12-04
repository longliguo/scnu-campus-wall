package edu.scnu.campuswall.api.dto.admin;

/** 后台身份和 CSRF 协议契约，独立于校园用户会话。 */
public final class AdminSessionDTO {
    private AdminSessionDTO() {}
    public record CsrfResponseDTO(String headerName, String token) {}
    public record AdminResponseDTO(String username) {}
}
