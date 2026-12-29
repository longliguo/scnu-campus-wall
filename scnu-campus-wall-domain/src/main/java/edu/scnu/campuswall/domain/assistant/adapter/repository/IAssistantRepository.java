package edu.scnu.campuswall.domain.assistant.adapter.repository;

import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantSettingsVO;
import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantTurnVO;
import java.util.List;

/**
 * 助手配置及按用户隔离的完整问答记录。
 *
 * @author llg
 * @since 2026/12/16
 */
public interface IAssistantRepository {
    int HISTORY_LIMIT = 20;

    /** 读取当前配置，尚未配置时返回关闭状态。 */
    AssistantSettingsVO settings();

    /** 持久化完整配置，失败时保留上一次保存的配置。 */
    void save(AssistantSettingsVO settings);

    /** 按时间从早到晚返回指定用户的最近问答，无记录时返回空列表。 */
    List<AssistantTurnVO> history(String user);

    /** 追加一轮完整问答，仅保留该用户最近 {@link #HISTORY_LIMIT} 轮。 */
    void append(String user, AssistantTurnVO turn);
}
