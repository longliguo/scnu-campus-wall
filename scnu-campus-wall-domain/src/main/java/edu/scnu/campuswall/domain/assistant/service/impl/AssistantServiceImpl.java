package edu.scnu.campuswall.domain.assistant.service.impl;

import edu.scnu.campuswall.domain.admin.service.IAdminAccountService;
import edu.scnu.campuswall.domain.assistant.adapter.port.IAssistantPort;
import edu.scnu.campuswall.domain.assistant.adapter.repository.IAssistantRepository;
import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantSettingsVO;
import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantTurnVO;
import edu.scnu.campuswall.domain.assistant.service.IAssistantService;
import edu.scnu.campuswall.types.exception.BusinessException;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * 管理助手配置和用户问答的上下文，只有完整回答才进入历史记录。
 *
 * @author llg
 * @since 2026/12/16
 */
@Service
public class AssistantServiceImpl implements IAssistantService {
    private static final Pattern API_KEY_PATTERN = Pattern.compile("[!-~]{1,1024}");
    private static final int CONTEXT_TURNS = 5;
    private static final String DISABLED_MESSAGE = "校园墙助手暂未开放";
    private final IAdminAccountService admins;
    private final IAssistantRepository store;
    private final IAssistantPort port;
    private final Set<String> pending = ConcurrentHashMap.newKeySet();

    public AssistantServiceImpl(IAdminAccountService admins, IAssistantRepository store, IAssistantPort port) {
        this.admins = admins;
        this.store = store;
        this.port = port;
    }

    @Override
    public AssistantSettingsVO settings(String admin) {
        admins.requireAdmin(admin);
        return store.settings();
    }

    @Override
    public synchronized void save(String admin, AssistantSettingsVO value) {
        AssistantSettingsVO old = settings(admin);
        port.validateEndpoint(value.endpoint());
        String key = value.key();
        if (key == null || key.isEmpty()) {
            if (!old.endpoint().equals(value.endpoint())) {
                throw BusinessException.invalid("更换接口地址时请重新填写 API Key");
            }
            key = old.key();
        }
        if (!API_KEY_PATTERN.matcher(key).matches()) {
            throw BusinessException.invalid("请填写有效的 API Key");
        }
        store.save(new AssistantSettingsVO(value.enabled(), value.endpoint(), key));
    }

    @Override
    public void test(String admin) {
        AssistantSettingsVO value = settings(admin);
        if (value.key().isEmpty()) {
            throw BusinessException.invalid("请先保存配置");
        }
        port.welcome(value);
        port.ask(value, List.of(), "请只回复 OK", (String ignored) -> {});
    }

    @Override
    public String welcome() {
        AssistantSettingsVO value = store.settings();
        return value.enabled() ? port.welcome(value) : DISABLED_MESSAGE;
    }

    @Override
    public List<AssistantTurnVO> history(String user) {
        return store.history(user);
    }

    @Override
    public void ask(String user, String question, Consumer<String> output) {
        AssistantSettingsVO value = store.settings();
        if (!value.enabled()) {
            throw BusinessException.invalid(DISABLED_MESSAGE);
        }
        if (!pending.add(user)) {
            throw BusinessException.invalid("请等待上一条回答结束");
        }
        try {
            List<AssistantTurnVO> turns = history(user);
            int start = Math.max(0, turns.size() - CONTEXT_TURNS);
            String answer = port.ask(value, turns.subList(start, turns.size()), question, output);
            store.append(user, new AssistantTurnVO(question, answer, System.currentTimeMillis()));
        } finally {
            pending.remove(user);
        }
    }
}
