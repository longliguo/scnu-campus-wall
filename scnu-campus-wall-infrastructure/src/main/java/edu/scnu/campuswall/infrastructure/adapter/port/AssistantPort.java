package edu.scnu.campuswall.infrastructure.adapter.port;

import edu.scnu.campuswall.domain.assistant.adapter.port.IAssistantPort;
import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantSettingsVO;
import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantTurnVO;
import edu.scnu.campuswall.infrastructure.gateway.AssistantClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

/**
 * 将领域问答按时间顺序转换为上游的成对消息。
 *
 * @author llg
 * @since 2026/12/16
 */
@Component
public class AssistantPort implements IAssistantPort {
    private final AssistantClient client;

    public AssistantPort(AssistantClient client) {
        this.client = client;
    }

    @Override
    public void validateEndpoint(String endpoint) {
        client.requireEndpoint(endpoint);
    }

    @Override
    public String welcome(AssistantSettingsVO settings) {
        return client.welcome(settings.endpoint(), settings.key());
    }

    @Override
    public String ask(AssistantSettingsVO settings, List<AssistantTurnVO> history, String question,
                      Consumer<String> output) {
        List<Map<String, String>> messages = new ArrayList<>(history.size() * 2 + 1);
        for (AssistantTurnVO turn : history) {
            messages.add(Map.of("role", "user", "content", turn.question()));
            messages.add(Map.of("role", "assistant", "content", turn.answer()));
        }
        messages.add(Map.of("role", "user", "content", question));
        return client.complete(settings.endpoint(), settings.key(), messages, output);
    }
}
