package edu.scnu.campuswall.trigger.http.user;

import edu.scnu.campuswall.api.dto.AssistantDTO.*;
import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantTurnVO;
import edu.scnu.campuswall.domain.assistant.service.IAssistantService;
import edu.scnu.campuswall.types.exception.BusinessException;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.web.bind.annotation.*;

/**
 * 按登录身份读取助手会话，并将回答分片写入事件流。
 *
 * @author llg
 * @since 2026/12/16
 */
@RestController
@RequestMapping("/api/v1/assistant")
public class AssistantController {
    private static final int MAX_QUESTION_LENGTH = 2000;
    private final IAssistantService service;
    private final BearerTokenHttpResolver session;

    public AssistantController(IAssistantService service, BearerTokenHttpResolver session) {
        this.service = service;
        this.session = session;
    }

    @GetMapping
    public HistoryResponseDTO history(@RequestHeader(name = "Authorization", required = false) String auth,
                                      @RequestParam(defaultValue = "false") boolean preview) {
        String user = session.requireUser(auth);
        List<AssistantTurnVO> turns = service.history(user);
        if (preview && !turns.isEmpty()) {
            turns = List.of(turns.get(turns.size() - 1));
        }
        return new HistoryResponseDTO(service.welcome(), turns.stream()
                .map((AssistantTurnVO turn) -> new TurnResponseDTO(turn.question(), turn.answer(), turn.time()))
                .toList());
    }

    @PostMapping
    public void ask(@RequestHeader(name = "Authorization", required = false) String auth,
                    @RequestBody QuestionRequestDTO request, HttpServletResponse response) throws IOException {
        String user = session.requireUser(auth);
        if (request.question() == null || request.question().isBlank()
                || request.question().length() > MAX_QUESTION_LENGTH) {
            throw BusinessException.invalid("请输入 1 至 2000 字的问题");
        }
        response.setContentType("text/event-stream;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Accel-Buffering", "no");
        PrintWriter writer = response.getWriter();
        try {
            service.ask(user, request.question().strip(), (String text) -> emit(writer, "text", text));
            emit(writer, "done", "");
        } catch (BusinessException error) {
            emit(writer, "failure", error.getMessage());
        }
    }

    /** 使用 ASCII 帧，微信分包时无需依赖 TextDecoder，也能保留换行与多字节字符。 */
    private void emit(PrintWriter writer, String type, String text) {
        writer.print("data: " + type + ":" + URLEncoder.encode(text, StandardCharsets.UTF_8) + "\n\n");
        writer.flush();
    }
}
