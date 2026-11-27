CREATE TABLE IF NOT EXISTS booking_reviews (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  booking_id BIGINT NOT NULL,
  reviewer_id BIGINT NULL,
  from_status VARCHAR(16) NOT NULL,
  to_status VARCHAR(16) NOT NULL,
  reason VARCHAR(500),
  reviewed_at DATETIME NOT NULL,
  INDEX reviews_booking (booking_id, id),
  FOREIGN KEY (booking_id) REFERENCES bookings (id),
  FOREIGN KEY (reviewer_id) REFERENCES users (id)
);

SET
  @lab_add_booking_archive = IF(
    EXISTS (
      SELECT
        1
      FROM
        information_schema.columns
      WHERE
        table_schema = DATABASE()
        AND table_name = 'bookings'
        AND column_name = 'archived'
    ),
    'SELECT 1',
    'ALTER TABLE bookings ADD COLUMN archived BOOLEAN NOT NULL DEFAULT FALSE'
  );

PREPARE lab_booking_upgrade
FROM
  @lab_add_booking_archive;

EXECUTE lab_booking_upgrade;

DEALLOCATE PREPARE lab_booking_upgrade;

INSERT INTO
  booking_reviews (
    booking_id,
    from_status,
    to_status,
    reason,
    reviewed_at
  )
SELECT
  b.id,
  '待审核',
  b.status,
  b.reason,
  COALESCE(b.updated_at, b.created_at)
FROM
  bookings b
WHERE
  b.status IN ('已通过', '已驳回', '已完成')
  AND NOT EXISTS (
    SELECT
      1
    FROM
      booking_reviews r
    WHERE
      r.booking_id = b.id
  );
