package edu.scnu.campuswall.domain.assistant.adapter.port;

import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantSettingsVO;
import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantTurnVO;
import java.util.List;
import java.util.function.Consumer;

/**
 * 助手服务接入能力。
 *
 * @author llg
 * @since 2026/12/16
 */
public interface IAssistantPort {
    /** 仅检查当前部署环境是否允许连接此地址，不发送请求。 */
    void validateEndpoint(String endpoint);

    /** 从已配置的助手服务读取欢迎语，不产生问答。 */
    String welcome(AssistantSettingsVO settings);

    /** 按上下文顺序发送提问，逐段输出内容，仅在正常结束后返回完整回答。 */
    String ask(AssistantSettingsVO settings, List<AssistantTurnVO> history, String question, Consumer<String> output);
}
