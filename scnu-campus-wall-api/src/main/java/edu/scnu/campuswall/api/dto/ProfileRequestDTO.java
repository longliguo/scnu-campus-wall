package edu.scnu.campuswall.api.dto;

public final class ProfileRequestDTO {
    private ProfileRequestDTO() {}

    public record LoginRequestDTO(String account) {}
    public record LoginResponseDTO(String token) {}
    public record UpdateRequestDTO(String nickname, String avatar) {}
    public record VerificationRequestDTO(String role, String sample, boolean accepted) {}
}
