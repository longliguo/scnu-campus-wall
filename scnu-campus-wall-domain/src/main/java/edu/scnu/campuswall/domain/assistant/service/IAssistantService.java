package edu.scnu.campuswall.domain.assistant.service;

import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantSettingsVO;
import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantTurnVO;
import java.util.List;
import java.util.function.Consumer;

/**
 * 助手配置管理与当前登录用户的会话操作。
 *
 * @author llg
 * @since 2026/12/16
 */
public interface IAssistantService {
    /** 确认管理员身份后读取配置，调用方不得向客户端返回密钥。 */
    AssistantSettingsVO settings(String admin);

    /** 校验管理员和配置，仅在地址不变时允许沿用原密钥。 */
    void save(String admin, AssistantSettingsVO settings);

    /** 使用管理员已保存的配置验证欢迎语和问答，不记录为用户会话。 */
    void test(String admin);

    /** 获取欢迎语，关闭时返回未开放提示。 */
    String welcome();

    /** 获取已认证用户的完整问答，顺序从早到晚。 */
    List<AssistantTurnVO> history(String user);

    /** 结合用户最近的问答生成回答并逐段输出，同一用户一次只处理一个问题。 */
    void ask(String user, String question, Consumer<String> output);
}
