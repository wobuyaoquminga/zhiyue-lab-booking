-- Additive, repeatable migration for both existing and new databases.
CREATE TABLE IF NOT EXISTS equipment_categories (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(40) NOT NULL UNIQUE,
  archived BOOLEAN NOT NULL DEFAULT FALSE
);

SET
  @has_equipment_category_archive = (
    SELECT
      COUNT(*)
    FROM
      information_schema.COLUMNS
    WHERE
      TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'equipment_categories'
      AND COLUMN_NAME = 'archived'
  );

SET
  @equipment_category_archive_sql = IF(
    @has_equipment_category_archive = 0,
    'ALTER TABLE equipment_categories ADD COLUMN archived BOOLEAN NOT NULL DEFAULT FALSE',
    'SELECT 1'
  );

PREPARE equipment_category_archive_stmt
FROM
  @equipment_category_archive_sql;

EXECUTE equipment_category_archive_stmt;

DEALLOCATE PREPARE equipment_category_archive_stmt;

SET
  @has_equipment_deleted = (
    SELECT
      COUNT(*)
    FROM
      information_schema.COLUMNS
    WHERE
      TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'equipment'
      AND COLUMN_NAME = 'deleted'
  );

SET
  @equipment_deleted_sql = IF(
    @has_equipment_deleted = 0,
    'ALTER TABLE equipment ADD COLUMN deleted BOOLEAN NOT NULL DEFAULT FALSE',
    'SELECT 1'
  );

PREPARE equipment_deleted_stmt
FROM
  @equipment_deleted_sql;

EXECUTE equipment_deleted_stmt;

DEALLOCATE PREPARE equipment_deleted_stmt;

SET
  @has_equipment_category = (
    SELECT
      COUNT(*)
    FROM
      information_schema.COLUMNS
    WHERE
      TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'equipment'
      AND COLUMN_NAME = 'category_id'
  );

SET
  @equipment_category_sql = IF(
    @has_equipment_category = 0,
    'ALTER TABLE equipment ADD COLUMN category_id BIGINT NULL',
    'SELECT 1'
  );

PREPARE equipment_category_stmt
FROM
  @equipment_category_sql;

EXECUTE equipment_category_stmt;

DEALLOCATE PREPARE equipment_category_stmt;

SET
  @has_equipment_category_fk = (
    SELECT
      COUNT(*)
    FROM
      information_schema.TABLE_CONSTRAINTS
    WHERE
      TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'equipment'
      AND CONSTRAINT_NAME = 'fk_equipment_category'
  );

SET
  @equipment_category_fk_sql = IF(
    @has_equipment_category_fk = 0,
    'ALTER TABLE equipment ADD CONSTRAINT fk_equipment_category FOREIGN KEY (category_id) REFERENCES equipment_categories (id)',
    'SELECT 1'
  );

PREPARE equipment_category_fk_stmt
FROM
  @equipment_category_fk_sql;

EXECUTE equipment_category_fk_stmt;

DEALLOCATE PREPARE equipment_category_fk_stmt;

CREATE TABLE IF NOT EXISTS repair_tickets (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  reporter_id BIGINT NOT NULL,
  lab_id BIGINT NULL,
  equipment_id BIGINT NULL,
  fault_category VARCHAR(16) NOT NULL DEFAULT '其他',
  title VARCHAR(100) NOT NULL,
  description VARCHAR(1000) NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT '待处理',
  result VARCHAR(1000) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  client_key VARCHAR(36) NOT NULL,
  active_equipment_id BIGINT GENERATED ALWAYS AS (
    CASE
      WHEN status IN ('待处理', '处理中') THEN equipment_id
      ELSE NULL
    END
  ) STORED,
  UNIQUE KEY uq_repair_request (reporter_id, client_key),
  UNIQUE KEY uq_repair_active_device (reporter_id, active_equipment_id),
  KEY ix_repair_status (status, created_at),
  FOREIGN KEY (reporter_id) REFERENCES users (id),
  FOREIGN KEY (lab_id) REFERENCES labs (id),
  FOREIGN KEY (equipment_id) REFERENCES equipment (id)
);

SET
  @has_repair_fault_category = (
    SELECT
      COUNT(*)
    FROM
      information_schema.COLUMNS
    WHERE
      TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'repair_tickets'
      AND COLUMN_NAME = 'fault_category'
  );

SET
  @repair_fault_category_sql = IF(
    @has_repair_fault_category = 0,
    'ALTER TABLE repair_tickets ADD COLUMN fault_category VARCHAR(16) NOT NULL DEFAULT ''其他''',
    'SELECT 1'
  );

PREPARE repair_fault_category_stmt
FROM
  @repair_fault_category_sql;

EXECUTE repair_fault_category_stmt;

DEALLOCATE PREPARE repair_fault_category_stmt;

CREATE TABLE IF NOT EXISTS repair_events (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  ticket_id BIGINT NOT NULL,
  actor_id BIGINT NOT NULL,
  from_status VARCHAR(16) NULL,
  to_status VARCHAR(16) NOT NULL,
  note VARCHAR(1000) NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY ix_repair_events_ticket (ticket_id, id),
  FOREIGN KEY (ticket_id) REFERENCES repair_tickets (id),
  FOREIGN KEY (actor_id) REFERENCES users (id)
);
