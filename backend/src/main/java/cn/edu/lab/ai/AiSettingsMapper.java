package cn.edu.lab.ai;

import java.time.LocalDateTime;
import org.apache.ibatis.annotations.*;

@Mapper
public interface AiSettingsMapper {
    record Settings(
        boolean enabled,
        String apiKey,
        String baseUrl,
        String model,
        double temperature,
        int maxTokens,
        boolean thinking
    ) {}

    @Select(
        """
        SELECT enabled, api_key AS apiKey, base_url AS baseUrl, model, temperature,
               max_tokens AS maxTokens, thinking
        FROM ai_settings WHERE id = 1
        """
    )
    Settings find();

    @Select(
        "SELECT DATE_FORMAT(updated_at, '%Y-%m-%dT%H:%i:%s') FROM ai_settings WHERE id = 1"
    )
    String updatedAt();

    @Update(
        """
        UPDATE ai_settings SET enabled = #{form.enabled}, api_key = #{apiKey}, base_url = #{form.baseUrl},
        model = #{form.model}, temperature = #{form.temperature}, max_tokens = #{form.maxTokens},
        thinking = #{form.thinking}, updated_at = #{now}, updated_by = #{userId}
        WHERE id = 1
        """
    )
    void update(AiSettingsController.SettingsForm form, String apiKey, LocalDateTime now, long userId);
}
