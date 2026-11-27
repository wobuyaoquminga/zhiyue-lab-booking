SET
  @today = DATE(CONVERT_TZ(UTC_TIMESTAMP(), '+00:00', '+08:00'));

SET
  @submitted = TIMESTAMP(@today, '09:12:00');

-- Seed demo users only on a fresh installation, so deleted accounts stay deleted.
INSERT IGNORE INTO
  users (id, account, name, college, role, password_hash)
SELECT
  *
FROM
  (
    SELECT
      101,
      'demo-student',
      '演示学生甲',
      '计算机科学与技术学院',
      'student',
      '$2a$10$5WOA4eWeHGv77zo3o9/oiO/vwJfWfc62/bsPG55/94EiE9yHhf54u'
    UNION ALL
    SELECT
      102,
      'demo-teacher',
      '演示教师',
      '计算机科学与技术学院',
      'teacher',
      '$2a$10$5WOA4eWeHGv77zo3o9/oiO/vwJfWfc62/bsPG55/94EiE9yHhf54u'
    UNION ALL
    SELECT
      103,
      'demo-admin',
      '演示管理员',
      '实验与设备管理处',
      'admin',
      '$2a$10$5WOA4eWeHGv77zo3o9/oiO/vwJfWfc62/bsPG55/94EiE9yHhf54u'
    UNION ALL
    SELECT
      104,
      'demo-student2',
      '演示学生乙',
      '理学院',
      'student',
      '$2a$10$5WOA4eWeHGv77zo3o9/oiO/vwJfWfc62/bsPG55/94EiE9yHhf54u'
    UNION ALL
    SELECT
      105,
      'demo-student3',
      '演示学生丙',
      '工程学院',
      'student',
      '$2a$10$5WOA4eWeHGv77zo3o9/oiO/vwJfWfc62/bsPG55/94EiE9yHhf54u'
  ) AS demo_users
WHERE
  NOT EXISTS (
    SELECT
      1
    FROM
      users
  );

INSERT IGNORE INTO
  labs (
    id,
    code,
    name,
    category,
    location,
    capacity,
    status,
    notes,
    hours
  )
VALUES
  (
    1,
    'A-302',
    '计算机实验室 A-302',
    '计算机',
    '信息楼 3 层',
    36,
    '开放中',
    '入场时出示预约记录。使用结束后关闭设备并清理工位。',
    '08:00–20:00'
  ),
  (
    2,
    'B-105',
    '生物实验室 B-105',
    '生物',
    '生命科学楼 1 层',
    24,
    '开放中',
    '入场后请按要求使用实验设备。',
    '08:00–20:00'
  ),
  (
    3,
    'C-210',
    '化学实验室 C-210',
    '化学',
    '化学楼 2 层',
    28,
    '开放中',
    '晚间入场请携带校园卡。',
    '08:00–22:00'
  ),
  (
    4,
    'D-401',
    '物理实验室 D-401',
    '物理',
    '理学楼 4 层',
    32,
    '开放中',
    '使用完毕后归还仪器。',
    '08:00–20:00'
  ),
  (
    5,
    'E-201',
    '智能制造实验室 E-201',
    '工程',
    '工程中心 2 层',
    20,
    '维护中',
    '请在教师指导下使用设备。',
    '08:00–20:00'
  ),
  (
    6,
    'A-305',
    '计算机实验室 A-305',
    '计算机',
    '信息楼 3 层',
    40,
    '暂停预约',
    '入场时出示预约记录。',
    '08:00–20:00'
  );

INSERT IGNORE INTO
  labs (
    id,
    code,
    name,
    category,
    location,
    capacity,
    status,
    notes
  )
WITH RECURSIVE
  numbers (n) AS (
    SELECT
      7
    UNION ALL
    SELECT
      n + 1
    FROM
      numbers
    WHERE
      n < 48
  ),
  rooms AS (
    SELECT
      n,
      CONCAT(
        ELT(MOD(n, 5) + 1, 'A', 'B', 'C', 'D', 'E'),
        '-',
        n + 500
      ) AS code,
      ELT(MOD(n, 5) + 1, '计算机', '生物', '化学', '物理', '工程') AS category,
      ELT(
        MOD(n, 5) + 1,
        '信息楼',
        '生命科学楼',
        '化学楼',
        '理学楼',
        '工程中心'
      ) AS building
    FROM
      numbers
  )
SELECT
  n,
  code,
  CONCAT(category, '实验室 ', code),
  category,
  CONCAT(building, ' ', 2 + MOD(n, 4), ' 层'),
  20 + 4 * MOD(n, 6),
  IF(n <= 25, '开放中', '暂停预约'),
  '入场时出示预约记录。'
FROM
  rooms;

INSERT IGNORE INTO
  equipment (id, code, name, lab_id, quantity, status, notes)
VALUES
  (1, 'EQ-00382', '台式计算机', 1, 36, '正常', ''),
  (2, 'EQ-00383', '数字投影仪', 1, 1, '正常', ''),
  (
    3,
    'EQ-00241',
    '光学显微镜',
    2,
    12,
    '维护中',
    '2 台送检，预计 11 月 27 日恢复使用。'
  ),
  (4, 'EQ-00196', '电子天平', 3, 8, '正常', ''),
  (5, 'EQ-00097', '数字示波器', 4, 6, '停用', ''),
  (6, 'EQ-00384', '白板', 1, 1, '正常', '');

INSERT IGNORE INTO
  notices (
    id,
    title,
    body,
    summary,
    lab_id,
    published_at,
    author_id
  )
VALUES
  (
    1,
    '化学实验室延长夜间开放时间',
    '自 12 月 1 日起，化学楼 C-210 实验室工作日开放时间延长至 22:00。新增的 20:00–22:00 时段可在预约页面选择。\n\n晚间入场请携带校园卡，使用完毕后在值班室登记离场。',
    '12 月起，化学实验室开放夜间时段至 22:00',
    3,
    TIMESTAMP(DATE_SUB(@today, INTERVAL 3 DAY), '09:00:00'),
    103
  ),
  (
    2,
    '信息楼 A-305 本周设备维护',
    '因设备维护，A-305 暂停预约。',
    NULL,
    6,
    TIMESTAMP(DATE_SUB(@today, INTERVAL 5 DAY), '14:30:00'),
    103
  ),
  (
    3,
    '开放 12 月课程实验预约',
    '请各任课教师提前提交课程实验预约。',
    NULL,
    NULL,
    TIMESTAMP(DATE_SUB(@today, INTERVAL 7 DAY), '10:00:00'),
    103
  ),
  (
    4,
    '实验室预约规则调整',
    '进入实验室时请出示预约记录。',
    NULL,
    NULL,
    TIMESTAMP(DATE_SUB(@today, INTERVAL 11 DAY), '10:00:00'),
    103
  ),
  (
    5,
    '12 月实验室安全培训',
    '12 月 2 日 15:00 在信息楼 101 举行实验室安全培训。首次预约的同学请携带校园卡参加。',
    NULL,
    NULL,
    NULL,
    103
  );

INSERT IGNORE INTO
  bookings (
    id,
    lab_id,
    user_id,
    date,
    slot,
    people,
    phone,
    purpose,
    status,
    reason,
    created_at,
    updated_at
  )
VALUES
  (
    18,
    1,
    101,
    DATE_ADD(@today, INTERVAL 1 DAY),
    '14:00–16:00',
    4,
    '13800004521',
    '数据库课程小组实验',
    '已通过',
    NULL,
    @submitted,
    TIMESTAMP(@today, '10:26:00')
  ),
  (
    19,
    4,
    101,
    DATE_SUB(@today, INTERVAL 4 DAY),
    '14:00–16:00',
    2,
    '13800004521',
    '物理课程实验',
    '已完成',
    NULL,
    DATE_SUB(@submitted, INTERVAL 5 DAY),
    NULL
  ),
  (
    20,
    6,
    101,
    DATE_SUB(@today, INTERVAL 6 DAY),
    '08:00–10:00',
    4,
    '13800004521',
    '计算机课程实验',
    '已驳回',
    '设备维护期间暂不开放预约。',
    DATE_SUB(@submitted, INTERVAL 7 DAY),
    NULL
  ),
  (
    21,
    3,
    101,
    DATE_SUB(@today, INTERVAL 7 DAY),
    '16:00–18:00',
    8,
    '13800004521',
    '化学课程实验',
    '已取消',
    NULL,
    DATE_SUB(@submitted, INTERVAL 8 DAY),
    NULL
  ),
  (
    24,
    2,
    101,
    DATE_ADD(@today, INTERVAL 3 DAY),
    '10:00–12:00',
    6,
    '13800004521',
    '生态学课程小组实验',
    '待审核',
    NULL,
    TIMESTAMP(@today, '11:05:00'),
    NULL
  ),
  (
    25,
    1,
    102,
    DATE_ADD(@today, INTERVAL 3 DAY),
    '14:00–16:00',
    12,
    '13800004522',
    '课堂实验',
    '待审核',
    NULL,
    TIMESTAMP(@today, '10:45:00'),
    NULL
  ),
  (
    26,
    4,
    104,
    DATE_ADD(@today, INTERVAL 4 DAY),
    '08:00–10:00',
    4,
    '13800004523',
    '自主实验',
    '待审核',
    NULL,
    TIMESTAMP(@today, '10:30:00'),
    NULL
  ),
  (
    27,
    6,
    105,
    DATE_ADD(@today, INTERVAL 4 DAY),
    '14:00–16:00',
    16,
    '13800004524',
    '课程实验',
    '待审核',
    NULL,
    TIMESTAMP(@today, '10:00:00'),
    NULL
  );

INSERT IGNORE INTO
  bookings (
    id,
    lab_id,
    user_id,
    date,
    slot,
    people,
    phone,
    purpose,
    status,
    created_at,
    updated_at
  )
WITH RECURSIVE
  numbers (n) AS (
    SELECT
      1
    UNION ALL
    SELECT
      n + 1
    FROM
      numbers
    WHERE
      n < 38
  ),
  days AS (
    SELECT
      0 AS day_number,
      32 AS total
    UNION ALL
    SELECT
      1,
      22
    UNION ALL
    SELECT
      2,
      27
    UNION ALL
    SELECT
      3,
      38
    UNION ALL
    SELECT
      4,
      20
    UNION ALL
    SELECT
      5,
      30
    UNION ALL
    SELECT
      6,
      17
    UNION ALL
    SELECT
      7,
      29
    UNION ALL
    SELECT
      8,
      19
    UNION ALL
    SELECT
      9,
      22
    UNION ALL
    SELECT
      10,
      34
    UNION ALL
    SELECT
      11,
      18
    UNION ALL
    SELECT
      12,
      28
    UNION ALL
    SELECT
      13,
      16
  )
SELECT
  100 + day_number * 40 + n,
  IF(
    MOD(n - 1, 23) < 4,
    MOD(n - 1, 23) + 1,
    MOD(n - 1, 23) + 3
  ),
  104 + MOD(n, 2),
  DATE_SUB(@today, INTERVAL day_number DAY),
  IF(n <= 23, '08:00–10:00', '10:00–12:00'),
  2 + MOD(n, 10),
  '13800004521',
  '实验课程',
  IF(MOD(n, 7) = 0, '已驳回', '已完成'),
  DATE_SUB(@submitted, INTERVAL(day_number + 1) DAY),
  DATE_SUB(@submitted, INTERVAL day_number DAY)
FROM
  days
  JOIN numbers ON numbers.n <= days.total;
