package cn.edu.lab.ai;

import cn.edu.lab.Access;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/ai/settings")
public class AiSettingsController {

    public record SettingsForm(
        boolean enabled,
        @Size(max = 200) String apiKey,
        boolean clearApiKey,
        @NotBlank @Size(max = 200) @Pattern(regexp = "https?://\\S+") String baseUrl,
        @NotBlank @Size(max = 60) String model,
        @DecimalMin("0") @DecimalMax("2") double temperature,
        @Min(256) @Max(8192) int maxTokens,
        boolean thinking
    ) {}

    private final AiSettingsMapper settings;
    private final AiChatService chat;
    private final Clock clock;

    public AiSettingsController(AiSettingsMapper settings, AiChatService chat, Clock clock) {
        this.settings = settings;
        this.chat = chat;
        this.clock = clock;
    }

    @GetMapping
    public Map<String, Object> get(HttpServletRequest request) {
        Access.admin(request);
        var current = settings.find();
        var result = new LinkedHashMap<String, Object>();
        result.put("enabled", current.enabled());
        result.put("hasApiKey", !current.apiKey().isBlank());
        result.put("apiKeyMasked", mask(current.apiKey()));
        result.put("baseUrl", current.baseUrl());
        result.put("model", current.model());
        result.put("temperature", current.temperature());
        result.put("maxTokens", current.maxTokens());
        result.put("thinking", current.thinking());
        result.put("updatedAt", settings.updatedAt());
        return result;
    }

    @PutMapping
    public Map<String, Object> save(@Valid @RequestBody SettingsForm form, HttpServletRequest request) {
        long userId = Access.admin(request).id();
        // 留空表示沿用原来的 Key，页面不会回显完整 Key。
        String apiKey = form.clearApiKey()
            ? ""
            : form.apiKey() == null || form.apiKey().isBlank()
                ? settings.find().apiKey()
                : form.apiKey().trim();
        settings.update(form, apiKey, LocalDateTime.now(clock), userId);
        return get(request);
    }

    @PostMapping("/test")
    public Map<String, String> test(HttpServletRequest request) {
        Access.admin(request);
        return Map.of("message", chat.testConnection());
    }

    static String mask(String apiKey) {
        if (apiKey.isBlank()) return "";
        if (apiKey.length() <= 8) return "****";
        return apiKey.substring(0, 3) + "****" + apiKey.substring(apiKey.length() - 4);
    }
}
