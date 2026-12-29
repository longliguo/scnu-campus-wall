package edu.scnu.campuswall.api.dto;

import java.util.List;

/**
 * 按同一助手的配置和会话接口归集传输类型，密钥仅用于写入请求。
 *
 * @author llg
 * @since 2026/12/16
 */
public final class AssistantDTO {
    private AssistantDTO() {}

    public record SettingsRequestDTO(Boolean enabled, String endpoint, String apiKey) {
        @Override
        public String toString() {
            return "SettingsRequestDTO[redacted]";
        }
    }

    public record SettingsResponseDTO(Boolean enabled, String endpoint, Boolean configured) {}

    public record QuestionRequestDTO(String question) {}

    public record TurnResponseDTO(String question, String answer, Long time) {}

    public record HistoryResponseDTO(String welcome, List<TurnResponseDTO> turns) {}
}
