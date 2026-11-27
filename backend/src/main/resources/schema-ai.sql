-- AI 助手配置只有一行，管理员在后台修改后立即生效。
CREATE TABLE IF NOT EXISTS ai_settings (
  id TINYINT PRIMARY KEY,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  api_key VARCHAR(200) NOT NULL DEFAULT '',
  base_url VARCHAR(200) NOT NULL DEFAULT 'https://api.deepseek.com',
  model VARCHAR(60) NOT NULL DEFAULT 'deepseek-flash',
  temperature DECIMAL(3, 2) NOT NULL DEFAULT 0.70,
  max_tokens INT NOT NULL DEFAULT 2048,
  thinking BOOLEAN NOT NULL DEFAULT FALSE,
  updated_at DATETIME,
  updated_by BIGINT
);

INSERT IGNORE INTO
  ai_settings (id)
VALUES
  (1);
