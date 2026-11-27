CREATE TABLE IF NOT EXISTS users (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  account VARCHAR(40) NOT NULL UNIQUE,
  name VARCHAR(40) NOT NULL,
  college VARCHAR(60) NOT NULL,
  role VARCHAR(12) NOT NULL,
  password_hash VARCHAR(72) NOT NULL,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  auth_version BIGINT NOT NULL DEFAULT 0
);

-- Existing installations keep all accounts and their history.
SET
  @lab_add_user_enabled = IF(
    EXISTS (
      SELECT
        1
      FROM
        information_schema.columns
      WHERE
        table_schema = DATABASE()
        AND table_name = 'users'
        AND column_name = 'enabled'
    ),
    'SELECT 1',
    'ALTER TABLE users ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE'
  );

PREPARE lab_user_upgrade
FROM
  @lab_add_user_enabled;

EXECUTE lab_user_upgrade;

DEALLOCATE PREPARE lab_user_upgrade;

SET
  @lab_add_user_auth_version = IF(
    EXISTS (
      SELECT
        1
      FROM
        information_schema.columns
      WHERE
        table_schema = DATABASE()
        AND table_name = 'users'
        AND column_name = 'auth_version'
    ),
    'SELECT 1',
    'ALTER TABLE users ADD COLUMN auth_version BIGINT NOT NULL DEFAULT 0'
  );

PREPARE lab_user_upgrade
FROM
  @lab_add_user_auth_version;

EXECUTE lab_user_upgrade;

DEALLOCATE PREPARE lab_user_upgrade;

CREATE TABLE IF NOT EXISTS labs (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(24) NOT NULL UNIQUE,
  name VARCHAR(80) NOT NULL,
  category VARCHAR(16) NOT NULL,
  location VARCHAR(80) NOT NULL,
  capacity INT NOT NULL,
  status VARCHAR(16) NOT NULL,
  photo MEDIUMTEXT,
  notes VARCHAR(600) NOT NULL DEFAULT '',
  hours VARCHAR(30) NOT NULL DEFAULT '08:00–20:00',
  deleted BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE IF NOT EXISTS equipment (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(30) NOT NULL UNIQUE,
  name VARCHAR(80) NOT NULL,
  lab_id BIGINT NOT NULL,
  quantity INT NOT NULL,
  status VARCHAR(16) NOT NULL,
  notes VARCHAR(600) NOT NULL DEFAULT '',
  FOREIGN KEY (lab_id) REFERENCES labs (id)
);

CREATE TABLE IF NOT EXISTS bookings (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  lab_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  date DATE NOT NULL,
  slot VARCHAR(20) NOT NULL,
  people INT NOT NULL,
  phone VARCHAR(24) NOT NULL,
  purpose VARCHAR(500) NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT '待审核',
  reason VARCHAR(500),
  created_at DATETIME NOT NULL,
  updated_at DATETIME,
  active_slot VARCHAR(20) GENERATED ALWAYS AS (
    CASE
      WHEN status IN ('待审核', '已通过') THEN slot
      ELSE NULL
    END
  ) STORED,
  UNIQUE KEY unique_active_booking (lab_id, date, active_slot),
  KEY booking_user (user_id, date),
  FOREIGN KEY (lab_id) REFERENCES labs (id),
  FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS notices (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  title VARCHAR(120) NOT NULL,
  body TEXT NOT NULL,
  summary VARCHAR(150),
  lab_id BIGINT,
  published_at DATETIME,
  author_id BIGINT NOT NULL,
  FOREIGN KEY (lab_id) REFERENCES labs (id),
  FOREIGN KEY (author_id) REFERENCES users (id)
);
