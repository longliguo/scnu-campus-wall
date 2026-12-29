package edu.scnu.campuswall.domain.assistant.model.valobj;

/**
 * 助手服务配置，字符串表示中不包含接入凭据。
 *
 * @author llg
 * @since 2026/12/16
 */
public record AssistantSettingsVO(Boolean enabled, String endpoint, String key) {
    @Override
    public String toString() {
        return "AssistantSettingsVO[redacted]";
    }
}
