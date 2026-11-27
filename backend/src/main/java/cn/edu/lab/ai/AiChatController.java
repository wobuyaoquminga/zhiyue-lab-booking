package cn.edu.lab.ai;

import cn.edu.lab.Access;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/ai")
public class AiChatController {

    private final AiChatService chat;

    public AiChatController(AiChatService chat) {
        this.chat = chat;
    }

    @GetMapping("/status")
    public Map<String, Object> status(HttpServletRequest request) {
        Access.user(request);
        return chat.status();
    }

    // 以 SSE 流式返回：delta 为回复片段，tool 为正在执行的查询，error 为失败原因，done 表示结束。
    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Map<String, Object>>> chat(
        @RequestBody AiChatService.ChatForm form,
        HttpServletRequest request
    ) {
        return chat.stream(Access.user(request), form);
    }

    @DeleteMapping("/sessions/{sessionId}")
    public void clear(@PathVariable String sessionId, HttpServletRequest request) {
        chat.clear(Access.user(request), sessionId);
    }
}
