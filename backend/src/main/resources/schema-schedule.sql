-- Add these tables to schema.sql for Spring SQL initialization.
CREATE TABLE IF NOT EXISTS schedule_days (
  lab_id BIGINT NOT NULL,
  day_of_week TINYINT NOT NULL,
  opens_at TIME NULL,
  closes_at TIME NULL,
  PRIMARY KEY (lab_id, day_of_week),
  FOREIGN KEY (lab_id) REFERENCES labs (id)
);

CREATE TABLE IF NOT EXISTS schedule_slots (
  lab_id BIGINT NOT NULL,
  day_of_week TINYINT NOT NULL,
  slot VARCHAR(11) NOT NULL,
  PRIMARY KEY (lab_id, day_of_week, slot),
  FOREIGN KEY (lab_id, day_of_week) REFERENCES schedule_days (lab_id, day_of_week)
);

CREATE TABLE IF NOT EXISTS schedule_closures (
  lab_id BIGINT NOT NULL,
  date DATE NOT NULL,
  PRIMARY KEY (lab_id, date),
  FOREIGN KEY (lab_id) REFERENCES labs (id)
);
