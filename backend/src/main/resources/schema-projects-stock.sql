-- Apply after schema.sql. Existing rows and history are preserved.
CREATE TABLE IF NOT EXISTS project_categories (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(60) NOT NULL UNIQUE,
  archived BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE IF NOT EXISTS projects (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(30) NOT NULL UNIQUE,
  name VARCHAR(100) NOT NULL,
  category_id BIGINT NOT NULL,
  lab_id BIGINT NOT NULL,
  teacher_id BIGINT NOT NULL,
  description VARCHAR(600) NOT NULL DEFAULT '',
  archived BOOLEAN NOT NULL DEFAULT FALSE,
  CONSTRAINT fk_project_category FOREIGN KEY (category_id) REFERENCES project_categories (id),
  CONSTRAINT fk_project_lab FOREIGN KEY (lab_id) REFERENCES labs (id),
  CONSTRAINT fk_project_teacher FOREIGN KEY (teacher_id) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS consumables (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(30) NOT NULL UNIQUE,
  name VARCHAR(80) NOT NULL,
  category VARCHAR(40) NOT NULL,
  unit VARCHAR(20) NOT NULL,
  stock INT NOT NULL DEFAULT 0,
  archived BOOLEAN NOT NULL DEFAULT FALSE,
  CONSTRAINT chk_consumable_stock CHECK (stock >= 0)
);

CREATE TABLE IF NOT EXISTS consumable_ledger (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  request_id VARCHAR(36) NOT NULL UNIQUE,
  consumable_id BIGINT NOT NULL,
  direction VARCHAR(7) NOT NULL,
  quantity INT NOT NULL,
  stock_after INT NOT NULL,
  purpose VARCHAR(200) NOT NULL,
  actor_id BIGINT NOT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  KEY consumable_ledger_item (consumable_id, id),
  CONSTRAINT fk_ledger_item FOREIGN KEY (consumable_id) REFERENCES consumables (id),
  CONSTRAINT fk_ledger_actor FOREIGN KEY (actor_id) REFERENCES users (id),
  CONSTRAINT chk_ledger_operation CHECK (direction IN ('IN', 'OUT', 'ARCHIVE')),
  CONSTRAINT chk_ledger_operation_qty CHECK (
    (
      direction = 'ARCHIVE'
      AND quantity = 0
    )
    OR (
      direction IN ('IN', 'OUT')
      AND quantity > 0
    )
  )
);

SET
  @old_ledger_direction = (
    SELECT
      CHARACTER_MAXIMUM_LENGTH = 3
    FROM
      information_schema.COLUMNS
    WHERE
      TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'consumable_ledger'
      AND COLUMN_NAME = 'direction'
  );

SET
  @ledger_archive_upgrade = IF(
    @old_ledger_direction,
    'ALTER TABLE consumable_ledger DROP CHECK chk_ledger_direction, DROP CHECK chk_ledger_quantity, MODIFY COLUMN direction VARCHAR(7) NOT NULL, ADD CONSTRAINT chk_ledger_operation CHECK (direction IN (''IN'', ''OUT'', ''ARCHIVE'')), ADD CONSTRAINT chk_ledger_operation_qty CHECK ((direction = ''ARCHIVE'' AND quantity = 0) OR (direction IN (''IN'', ''OUT'') AND quantity > 0))',
    'SELECT 1'
  );

PREPARE ledger_archive_stmt
FROM
  @ledger_archive_upgrade;

EXECUTE ledger_archive_stmt;

DEALLOCATE PREPARE ledger_archive_stmt;
