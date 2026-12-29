package edu.scnu.campuswall.trigger.http.admin;

import edu.scnu.campuswall.api.dto.AssistantDTO.*;
import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantSettingsVO;
import edu.scnu.campuswall.domain.assistant.service.IAssistantService;
import edu.scnu.campuswall.types.exception.BusinessException;
import java.net.URI;
import java.net.URISyntaxException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * 管理助手配置，校验地址格式并隐藏已保存的密钥。
 *
 * @author llg
 * @since 2026/12/16
 */
@RestController
@RequestMapping("/api/admin/v1/assistant")
public class AdminAssistantController {
    private static final int MAX_ENDPOINT_LENGTH = 512;
    private static final int MAX_PORT = 65535;
    private final IAssistantService service;

    public AdminAssistantController(IAssistantService service) {
        this.service = service;
    }

    @GetMapping
    public SettingsResponseDTO get(@AuthenticationPrincipal AdminPrincipal admin) {
        AssistantSettingsVO value = service.settings(admin.id());
        return new SettingsResponseDTO(value.enabled(), value.endpoint(), !value.key().isEmpty());
    }

    @PutMapping
    public void save(@AuthenticationPrincipal AdminPrincipal admin, @RequestBody SettingsRequestDTO request) {
        if (request.enabled() == null || request.endpoint() == null
                || request.endpoint().length() > MAX_ENDPOINT_LENGTH) {
            throw BusinessException.invalid("请检查接口地址和启用开关");
        }
        URI uri;
        try {
            uri = new URI(request.endpoint());
        } catch (URISyntaxException error) {
            throw BusinessException.invalid("接口地址格式错误");
        }
        if ((!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme()))
                || uri.getHost() == null || uri.getRawAuthority().endsWith(":")
                || uri.getPort() == 0 || uri.getPort() > MAX_PORT
                || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null
                || !uri.getRawPath().endsWith("/v1/chat/completions")) {
            throw BusinessException.invalid("请输入以 /v1/chat/completions 结尾的 agents 完整 HTTP 或 HTTPS 地址");
        }
        service.save(admin.id(), new AssistantSettingsVO(request.enabled(), request.endpoint(), request.apiKey()));
    }

    @PostMapping("/test")
    public void test(@AuthenticationPrincipal AdminPrincipal admin) {
        service.test(admin.id());
    }
}
