package cn.edu.lab.ai;

import cn.edu.lab.AuthController;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.deepseek.DeepSeekChatModel;
import org.springframework.ai.deepseek.DeepSeekChatOptions;
import org.springframework.ai.deepseek.api.DeepSeekApi;
import org.springframework.ai.retry.RetryUtils;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.session.compaction.TurnCountTrigger;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import org.springframework.ai.session.jdbc.JdbcSessionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

/**
 * AI 对话服务：按后台配置创建 DeepSeek 模型，配置变化后下一次请求自动使用新配置；
 * 会话记忆保存在 MySQL（Spring AI Session JDBC），按「用户 id + 前端会话 id」隔离。
 */
@Service
public class AiChatService {

    public record ChatForm(String sessionId, String message, boolean regenerate) {}

    private static final Logger log = LoggerFactory.getLogger(AiChatService.class);

    private final AiSettingsMapper settings;
    private final AiLabTools tools;
    private final SessionService sessions;
    private final Clock clock;
    private AiSettingsMapper.Settings currentSettings;
    private ChatClient currentClient;

    public AiChatService(AiSettingsMapper settings, AiLabTools tools, DataSource dataSource, Clock clock) {
        this.settings = settings;
        this.tools = tools;
        this.clock = clock;
        this.sessions = DefaultSessionService.builder()
            .sessionRepository(JdbcSessionRepository.builder().dataSource(dataSource).build())
            .defaultTimeToLive(Duration.ofDays(7))
            .build();
    }

    public Map<String, Object> status() {
        var current = settings.find();
        return Map.of(
            "enabled",
            current.enabled(),
            "configured",
            !current.apiKey().isBlank(),
            "model",
            current.model()
        );
    }

    public Flux<ServerSentEvent<Map<String, Object>>> stream(AuthController.User user, ChatForm form) {
        var current = settings.find();
        if (!current.enabled()) return Flux.just(event("error", "message", "AI 助手已被管理员关闭"));
        if (current.apiKey().isBlank()) {
            return Flux.just(
                event("error", "message", "AI 助手尚未配置 API Key，请联系管理员在后台「AI 助手设置」中填写")
            );
        }
        if (form.message() == null || form.message().isBlank() || form.message().length() > 2000) {
            return Flux.just(event("error", "message", "请输入 2000 字以内的问题"));
        }

        String sessionId = sessionId(user, form.sessionId());
        if (form.regenerate()) dropLastTurn(sessionId);

        Sinks.Many<ServerSentEvent<Map<String, Object>>> events = Sinks.many()
            .unicast()
            .onBackpressureBuffer();
        Consumer<ServerSentEvent<Map<String, Object>>> emit = item ->
            events.emitNext(item, Sinks.EmitFailureHandler.busyLooping(Duration.ofSeconds(1)));
        Consumer<String> notice = text -> emit.accept(event("tool", "text", text));

        var subscription = client(current)
            .prompt()
            .system(systemPrompt(user))
            .user(form.message().trim())
            .advisors(SessionAdvisors.session(sessionId))
            .tools(tools)
            .toolContext(Map.of(AiLabTools.USER, user, AiLabTools.NOTICE, notice))
            .stream()
            .chatResponse()
            .subscribe(
                response -> {
                    String text = textOf(response);
                    if (!text.isEmpty()) emit.accept(event("delta", "text", text));
                },
                error -> {
                    log.warn("AI 对话失败: {}", error.toString());
                    emit.accept(event("error", "message", friendlyMessage(error)));
                    events.tryEmitComplete();
                },
                () -> {
                    emit.accept(event("done", "sessionId", form.sessionId()));
                    events.tryEmitComplete();
                }
            );
        // 用户点击「停止生成」会断开连接，这里同时取消对模型的请求。
        return events.asFlux().doFinally(signal -> subscription.dispose());
    }

    public void clear(AuthController.User user, String clientSessionId) {
        sessions.delete(sessionId(user, clientSessionId));
    }

    public String testConnection() {
        var current = settings.find();
        if (current.apiKey().isBlank()) throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "请先填写 API Key"
        );
        try {
            var response = chatModel(current).call(
                new Prompt(
                    new UserMessage("你好，请只回复：连接成功"),
                    DeepSeekChatOptions.builder().maxTokens(16).disableThinking().build()
                )
            );
            return "连接成功，模型 " + current.model() + " 回复：" + textOf(response);
        } catch (RuntimeException error) {
            log.warn("AI 连接测试失败: {}", error.toString());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, friendlyMessage(error));
        }
    }

    private synchronized ChatClient client(AiSettingsMapper.Settings current) {
        if (!current.equals(currentSettings)) {
            currentClient = ChatClient.builder(chatModel(current))
                .defaultAdvisors(
                    SessionAdvisors.builder(sessions)
                        .compaction(
                            new TurnCountTrigger(20),
                            WindowCompactionStrategy.builder().lastTurns(10).build()
                        )
                        .build()
                )
                .build();
            currentSettings = current;
        }
        return currentClient;
    }

    private static DeepSeekChatModel chatModel(AiSettingsMapper.Settings current) {
        var api = DeepSeekApi.builder().baseUrl(current.baseUrl()).apiKey(current.apiKey()).build();
        var options = DeepSeekChatOptions.builder()
            .thinking(
                current.thinking()
                    ? DeepSeekApi.ChatCompletionRequest.Thinking.ENABLED
                    : DeepSeekApi.ChatCompletionRequest.Thinking.DISABLED
            )
            .model(current.model())
            .temperature(current.temperature())
            .maxTokens(current.maxTokens())
            .build();
        return DeepSeekChatModel.builder()
            .deepSeekApi(api)
            .options(options)
            .retryTemplate(RetryUtils.SHORT_RETRY_TEMPLATE)
            .build();
    }

    private String systemPrompt(AuthController.User user) {
        var today = LocalDate.now(clock);
        String role = switch (user.role()) {
            case "admin" -> "管理员";
            case "teacher" -> "教师";
            default -> "学生";
        };
        return """
        你是「智约实验室」校园实验室预约系统的 AI 智能助手，用简洁的中文回答。
        今天是 %s（%s，北京时间）。当前用户：%s（%s）。

        规则：
        1. 实验室、空闲时段、设备和预约记录必须调用工具查询，不要编造；工具返回空结果时如实说明。
        2. 预约前收齐：实验室、日期、时段、人数、联系电话、用途。时段使用查询结果里的原文。
           先用列表复述全部信息并询问「确认提交吗？」，用户明确确认后才调用 createBooking。
        3. 取消预约前先说明要取消的预约并等待用户确认，再调用 cancelBooking。
        4. 管理员账号只能查询，不能提交或取消预约。
        5. 多条结果用 Markdown 表格展示；与实验室预约无关的问题可以简短回答。
        6. 工具返回失败原因时，把原因告诉用户并给出下一步建议。
        """.formatted(
            today,
            today.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.CHINA),
            user.name(),
            role
        );
    }

    // 重新生成：删除本会话最后一轮问答，再用同一个问题重新提问。
    private void dropLastTurn(String sessionId) {
        if (sessions.findById(sessionId) == null) return;
        var messages = sessions.getActiveMessages(sessionId);
        int lastUser = -1;
        for (int index = 0; index < messages.size(); index++) {
            if (messages.get(index) instanceof UserMessage) lastUser = index;
        }
        if (lastUser < 0) return;
        sessions.delete(sessionId);
        sessions.create(CreateSessionRequest.builder().id(sessionId).build());
        for (int index = 0; index < lastUser; index++) sessions.appendMessage(sessionId, messages.get(index));
    }

    private static String sessionId(AuthController.User user, String clientSessionId) {
        if (clientSessionId == null || !clientSessionId.matches("[A-Za-z0-9-]{8,64}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "会话编号无效");
        }
        return "lab-" + user.id() + "-" + clientSessionId;
    }

    private static String textOf(ChatResponse response) {
        if (
            response == null || response.getResult() == null || response.getResult().getOutput() == null
        ) return "";
        String text = response.getResult().getOutput().getText();
        return text == null ? "" : text;
    }

    private static ServerSentEvent<Map<String, Object>> event(String name, String key, Object value) {
        return ServerSentEvent.<Map<String, Object>>builder(Map.of(key, value)).event(name).build();
    }

    static String friendlyMessage(Throwable error) {
        for (var cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof WebClientResponseException response) {
                return switch (response.getStatusCode().value()) {
                    case 401 -> "API Key 无效，请联系管理员在后台检查 DeepSeek API Key";
                    case 402 -> "DeepSeek 账户余额不足，请联系管理员充值";
                    case 429 -> "请求过于频繁，请稍后再试";
                    case 400, 404, 422 -> "模型请求被拒绝，请联系管理员检查模型名称和参数";
                    default -> "AI 服务暂时不可用，请稍后重试";
                };
            }
            if (
                cause instanceof WebClientRequestException ||
                cause instanceof org.springframework.web.client.ResourceAccessException
            ) return "无法连接 AI 服务，请检查服务地址或网络";
        }
        String text = String.valueOf(error.getMessage());
        if (
            text.contains("401") || text.contains("Authentication")
        ) return "API Key 无效，请联系管理员在后台检查 DeepSeek API Key";
        if (
            text.contains("402") || text.contains("Insufficient Balance")
        ) return "DeepSeek 账户余额不足，请联系管理员充值";
        if (text.contains("429")) return "请求过于频繁，请稍后再试";
        return "AI 服务暂时不可用，请稍后重试";
    }
}
