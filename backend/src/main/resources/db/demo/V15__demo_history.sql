-- Demo history for the running app: more books and members, plus loans, holds, fines, payments,
-- notifications, reviews and wishlist items, dated relative to the day the migration runs.
--
-- This file lives in db/demo, not db/migration: the app reads both folders (application.yml), the tests
-- read only db/migration, so the tests keep the plain V1-V14 data. Passwords: Password@123 for every
-- new member, as in V14.
--
-- Relative dates: @today is the library's calendar day (Asia/Ho_Chi_Minh, the default app.timezone).
-- Timestamps stay in UTC; 02:00 UTC is 09:00 in the library, so a timestamp falls on the same library day.
-- After the migration "today" keeps moving, so overdue loans grow older and READY holds expire on schedule,
-- exactly as real data would.
--
-- Scenarios (members are memberN@library.local):
--   member1   2 active loans (one overdue, one due soon), a READY hold, a PENDING hold, a paid fine
--   member4   an overdue loan and a 40,000 VND unpaid fine
--   member5   a 60,000 VND unpaid fine: over the 50,000 limit, so borrowing and renewing are blocked
--   member7   a 30,000 VND fine with a 10,000 VND part payment
--   member8   a waived fine
--   Clean Code: all 3 copies on loan with two PENDING holds; Effective Java: one copy READY for member1
--   One copy LOST (LIB-0007-3) and one DAMAGED (LIB-0010-3).

SET @now = UTC_TIMESTAMP(6);
SET @today = DATE(CONVERT_TZ(@now, '+00:00', '+07:00'));
SET @pw = '$2a$10$/E0AF9hECPWA6QYDxqBDEeKq4kS9RCgyja/ggSC6BeprwIQ5veaGq';

-- ---------------------------------------------------------------------------------------------------
-- Catalog: 20 more books with 2 copies each. Sample ISBNs with valid checksums, as in V4.
-- Names are inserted only when missing, so a database that already has them keeps its rows.
-- ---------------------------------------------------------------------------------------------------

INSERT INTO publishers (name, created_at, updated_at)
SELECT p.name, @now, @now
FROM (SELECT 'Pearson' AS name
      UNION ALL SELECT 'Wiley'
      UNION ALL SELECT 'McGraw-Hill'
      UNION ALL SELECT 'O''Reilly Media'
      UNION ALL SELECT 'Cengage Learning'
      UNION ALL SELECT 'Bantam'
      UNION ALL SELECT 'Oxford University Press'
      UNION ALL SELECT 'Farrar, Straus and Giroux'
      UNION ALL SELECT 'NXB Giáo dục Việt Nam'
      UNION ALL SELECT 'NXB Đại học Quốc gia TP.HCM'
      UNION ALL SELECT 'NXB Khoa học và Kỹ thuật') p
WHERE NOT EXISTS (SELECT 1 FROM publishers x WHERE x.name = p.name);

INSERT INTO categories (name, description, created_at, updated_at)
SELECT c.name, c.description, @now, @now
FROM (SELECT 'Mathematics' AS name, 'Calculus, algebra, probability and discrete mathematics' AS description
      UNION ALL SELECT 'Economics', 'Economics, decision making and business'
      UNION ALL SELECT 'Science', 'Physics, biology and popular science') c
WHERE NOT EXISTS (SELECT 1 FROM categories x WHERE x.name = c.name);

CREATE TEMPORARY TABLE demo_books (
    isbn        VARCHAR(17),
    title       VARCHAR(255),
    subtitle    VARCHAR(255),
    publisher   VARCHAR(150),
    year        SMALLINT,
    language    VARCHAR(10),
    pages       INT,
    description VARCHAR(500)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

INSERT INTO demo_books VALUES
    ('9786045500019', 'Clean Architecture', 'A Craftsman''s Guide to Software Structure and Design', 'Prentice Hall', 2017, 'en', 432,
        'Principles for structuring software systems.'),
    ('9786045500026', 'Operating System Concepts', NULL, 'Wiley', 2018, 'en', 976,
        'Processes, memory, storage and protection.'),
    ('9786045500033', 'Computer Networking', 'A Top-Down Approach', 'Pearson', 2021, 'en', 800,
        'Networking from the application layer down.'),
    ('9786045500040', 'Database System Concepts', NULL, 'McGraw-Hill', 2019, 'en', 1376,
        'Relational design, SQL, transactions and storage.'),
    ('9786045500057', 'Artificial Intelligence', 'A Modern Approach', 'Pearson', 2020, 'en', 1136,
        'Search, logic, probability and learning.'),
    ('9786045500064', 'Designing Data-Intensive Applications', NULL, 'O''Reilly Media', 2017, 'en', 616,
        'Reliable, scalable and maintainable data systems.'),
    ('9786045500071', 'Head First Design Patterns', NULL, 'O''Reilly Media', 2020, 'en', 672,
        NULL),
    ('9786045500088', 'Giáo trình Lập trình hướng đối tượng', NULL, 'NXB Đại học Quốc gia TP.HCM', 2020, 'vi', 280,
        'Giáo trình cho sinh viên năm hai.'),
    ('9786045500095', 'Giáo trình Cấu trúc dữ liệu và giải thuật', NULL, 'NXB Khoa học và Kỹ thuật', 2019, 'vi', 360,
        NULL),
    ('9786045500101', 'Calculus', 'Early Transcendentals', 'Cengage Learning', 2015, 'en', 1368,
        NULL),
    ('9786045500118', 'Linear Algebra and Its Applications', NULL, 'Pearson', 2016, 'en', 576,
        NULL),
    ('9786045500125', 'Discrete Mathematics and Its Applications', NULL, 'McGraw-Hill', 2018, 'en', 1120,
        NULL),
    ('9786045500132', 'Giáo trình Giải tích 1', NULL, 'NXB Giáo dục Việt Nam', 2017, 'vi', 300,
        NULL),
    ('9786045500149', 'Xác suất thống kê', NULL, 'NXB Đại học Quốc gia TP.HCM', 2015, 'vi', 260,
        NULL),
    ('9786045500156', 'Principles of Economics', NULL, 'Cengage Learning', 2020, 'en', 888,
        NULL),
    ('9786045500163', 'Thinking, Fast and Slow', NULL, 'Farrar, Straus and Giroux', 2011, 'en', 499,
        'How two systems of thought shape our judgement.'),
    ('9786045500170', 'A Brief History of Time', NULL, 'Bantam', 1998, 'en', 212,
        NULL),
    ('9786045500187', 'The Selfish Gene', NULL, 'Oxford University Press', 2016, 'en', 496,
        NULL),
    ('9786045500194', 'Harry Potter and the Chamber of Secrets', NULL, 'Bloomsbury', 1998, 'en', 251,
        'The second Harry Potter novel.'),
    ('9786045500200', 'Tôi Thấy Hoa Vàng Trên Cỏ Xanh', NULL, 'NXB Trẻ', 2018, 'vi', 378,
        'Tuổi thơ ở một làng quê nghèo.');

INSERT INTO books (isbn, title, subtitle, publisher_id, publication_year, language, pages, description, cover_url,
                   created_at, updated_at)
SELECT d.isbn, d.title, d.subtitle, (SELECT MIN(p.id) FROM publishers p WHERE p.name = d.publisher),
       d.year, d.language, d.pages, d.description, NULL, @now, @now
FROM demo_books d
WHERE NOT EXISTS (SELECT 1 FROM books b WHERE b.isbn = d.isbn);

CREATE TEMPORARY TABLE demo_book_authors (isbn VARCHAR(17), author VARCHAR(150))
    DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

INSERT INTO demo_book_authors VALUES
    ('9786045500019', 'Robert C. Martin'),
    ('9786045500026', 'Abraham Silberschatz'), ('9786045500026', 'Peter B. Galvin'), ('9786045500026', 'Greg Gagne'),
    ('9786045500033', 'James F. Kurose'), ('9786045500033', 'Keith W. Ross'),
    ('9786045500040', 'Abraham Silberschatz'), ('9786045500040', 'Henry F. Korth'), ('9786045500040', 'S. Sudarshan'),
    ('9786045500057', 'Stuart Russell'), ('9786045500057', 'Peter Norvig'),
    ('9786045500064', 'Martin Kleppmann'),
    ('9786045500071', 'Eric Freeman'), ('9786045500071', 'Elisabeth Robson'),
    ('9786045500088', 'Nguyễn Thanh Bình'),
    ('9786045500095', 'Đỗ Xuân Lôi'),
    ('9786045500101', 'James Stewart'),
    ('9786045500118', 'David C. Lay'),
    ('9786045500125', 'Kenneth H. Rosen'),
    ('9786045500132', 'Nguyễn Đình Trí'),
    ('9786045500149', 'Đào Hữu Hồ'),
    ('9786045500156', 'N. Gregory Mankiw'),
    ('9786045500163', 'Daniel Kahneman'),
    ('9786045500170', 'Stephen Hawking'),
    ('9786045500187', 'Richard Dawkins'),
    ('9786045500194', 'J.K. Rowling'),
    ('9786045500200', 'Nguyễn Nhật Ánh');

INSERT INTO authors (name, bio, created_at, updated_at)
SELECT DISTINCT a.author, NULL, @now, @now
FROM demo_book_authors a
WHERE NOT EXISTS (SELECT 1 FROM authors x WHERE x.name = a.author);

INSERT INTO book_authors (book_id, author_id)
SELECT b.id, MIN(au.id)
FROM demo_book_authors a
JOIN books b ON b.isbn = a.isbn
JOIN authors au ON au.name = a.author
WHERE NOT EXISTS (SELECT 1 FROM book_authors x WHERE x.book_id = b.id)
GROUP BY b.id, a.author;

CREATE TEMPORARY TABLE demo_book_categories (isbn VARCHAR(17), category VARCHAR(100))
    DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

INSERT INTO demo_book_categories VALUES
    ('9786045500019', 'Computer Science'), ('9786045500019', 'Software Engineering'),
    ('9786045500026', 'Computer Science'),
    ('9786045500033', 'Computer Science'),
    ('9786045500040', 'Computer Science'),
    ('9786045500057', 'Computer Science'),
    ('9786045500064', 'Computer Science'), ('9786045500064', 'Software Engineering'),
    ('9786045500071', 'Software Engineering'),
    ('9786045500088', 'Computer Science'),
    ('9786045500095', 'Computer Science'), ('9786045500095', 'Algorithms'),
    ('9786045500101', 'Mathematics'),
    ('9786045500118', 'Mathematics'),
    ('9786045500125', 'Mathematics'), ('9786045500125', 'Algorithms'),
    ('9786045500132', 'Mathematics'),
    ('9786045500149', 'Mathematics'),
    ('9786045500156', 'Economics'),
    ('9786045500163', 'Economics'),
    ('9786045500170', 'Science'),
    ('9786045500187', 'Science'),
    ('9786045500194', 'Fiction'), ('9786045500194', 'Fantasy'),
    ('9786045500200', 'Văn học Việt Nam');

INSERT INTO book_categories (book_id, category_id)
SELECT b.id, MIN(c.id)
FROM demo_book_categories dc
JOIN books b ON b.isbn = dc.isbn
JOIN categories c ON c.name = dc.category
WHERE NOT EXISTS (SELECT 1 FROM book_categories x WHERE x.book_id = b.id)
GROUP BY b.id, dc.category;

-- Two copies per new book, numbered like V14: LIB-<book id>-<n>.
INSERT INTO book_copies (book_id, barcode, status, location, acquired_at, created_at, updated_at)
SELECT b.id,
       CONCAT('LIB-', LPAD(b.id, 4, '0'), '-', n.n),
       'AVAILABLE',
       CONCAT(CHAR(65 + (b.id - 1) DIV 5), '-', LPAD(b.id, 2, '0'), '-', n.n),
       DATE '2025-06-01',
       @now,
       @now
FROM books b
JOIN demo_books d ON d.isbn = b.isbn
CROSS JOIN (SELECT 1 AS n UNION ALL SELECT 2) n
WHERE NOT EXISTS (SELECT 1 FROM book_copies x WHERE x.book_id = b.id)
ORDER BY b.id, n.n;

-- ---------------------------------------------------------------------------------------------------
-- Members: member4..member15 (password Password@123).
-- ---------------------------------------------------------------------------------------------------

INSERT INTO users (email, password_hash, full_name, phone, role, status, must_change_password, created_at, updated_at)
SELECT m.email, @pw, m.full_name, m.phone, 'MEMBER', 'ACTIVE', FALSE,
       TIMESTAMP(DATE_SUB(@today, INTERVAL m.days_ago DAY), '02:00:00'),
       TIMESTAMP(DATE_SUB(@today, INTERVAL m.days_ago DAY), '02:00:00')
FROM (SELECT 'member4@library.local' AS email, 'Lê Hoàng Dũng' AS full_name, '0901000004' AS phone, 180 AS days_ago
      UNION ALL SELECT 'member5@library.local',  'Võ Minh Khang',    '0901000005', 170
      UNION ALL SELECT 'member6@library.local',  'Phạm Thị Hạnh',    '0901000006', 160
      UNION ALL SELECT 'member7@library.local',  'Đặng Quốc Bảo',    '0901000007', 150
      UNION ALL SELECT 'member8@library.local',  'Bùi Thị Lan',      '0901000008', 140
      UNION ALL SELECT 'member9@library.local',  'Hoàng Văn Nam',    '0901000009', 130
      UNION ALL SELECT 'member10@library.local', 'Ngô Thị Mai',      '0901000010', 120
      UNION ALL SELECT 'member11@library.local', 'Đỗ Thành Long',    '0901000011', 110
      UNION ALL SELECT 'member12@library.local', 'Huỳnh Ngọc Trâm',  '0901000012', 100
      UNION ALL SELECT 'member13@library.local', 'Trương Gia Phúc',  '0901000013', 95
      UNION ALL SELECT 'member14@library.local', 'Lý Thu Thảo',      NULL,         90
      UNION ALL SELECT 'member15@library.local', 'Phan Anh Tuấn',    NULL,         85) m
WHERE NOT EXISTS (SELECT 1 FROM users x WHERE x.email = m.email);

-- The V14 accounts were created when V14 ran; date them before their first demo loan.
UPDATE users
SET created_at = TIMESTAMP(DATE_SUB(@today, INTERVAL 200 DAY), '02:00:00')
WHERE email IN ('librarian@library.local', 'member1@library.local', 'member2@library.local',
                'member3@library.local')
  AND created_at > TIMESTAMP(DATE_SUB(@today, INTERVAL 200 DAY), '02:00:00');

SET @librarian = (SELECT id FROM users WHERE email = 'librarian@library.local');
SET @admin = (SELECT id FROM users WHERE email = 'admin@library.local');

-- ---------------------------------------------------------------------------------------------------
-- Loans. out = days ago it was checked out, due = due date relative to today (negative = past),
-- back = days ago it was returned (NULL = still on loan). A loan runs 14 days; a renewal restarts it.
-- ---------------------------------------------------------------------------------------------------

CREATE TEMPORARY TABLE demo_loans (
    ref      VARCHAR(5),
    barcode  VARCHAR(50),
    member   VARCHAR(255),
    out_days INT,
    due_days INT,
    back     INT NULL,
    renewals INT
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

INSERT INTO demo_loans VALUES
    -- Active: Clean Code is fully on loan (two PENDING holds below).
    ('A1',  'LIB-0001-1', 'member2@library.local',  10,   4, NULL, 0),
    ('A2',  'LIB-0001-2', 'member6@library.local',   8,   6, NULL, 0),
    ('A3',  'LIB-0001-3', 'member10@library.local',  5,   9, NULL, 0),
    -- Active: Effective Java, two copies out, the third READY for member1.
    ('A4',  'LIB-0002-1', 'member4@library.local',  30, -16, NULL, 0),
    ('A5',  'LIB-0002-2', 'member7@library.local',   6,   8, NULL, 0),
    -- Active: overdue and due-soon loans.
    ('A6',  'LIB-0006-1', 'member1@library.local',  20,  -6, NULL, 0),
    ('A7',  'LIB-0011-1', 'member1@library.local',  26,   2, NULL, 1),
    ('A8',  'LIB-0007-1', 'member2@library.local',  13,   1, NULL, 0),
    ('A9',  'LIB-0017-1', 'member9@library.local',  16,  -2, NULL, 0),
    ('A10', 'LIB-0008-1', 'member11@library.local',  3,  11, NULL, 0),
    ('A11', 'LIB-0013-1', 'member12@library.local',  2,  12, NULL, 0),
    ('A12', 'LIB-0019-1', 'member13@library.local',  9,   5, NULL, 0),
    ('A13', 'LIB-0004-1', 'member14@library.local', 11,   3, NULL, 0),
    ('A14', 'LIB-0005-1', 'member15@library.local',  7,   7, NULL, 0),
    ('A15', 'LIB-0015-1', 'member8@library.local',   4,  10, NULL, 0),
    ('A16', 'LIB-0003-1', 'member8@library.local',  12,   2, NULL, 0),
    -- Returned late, with the fines below.
    ('R2',  'LIB-0003-2', 'member4@library.local',  40, -26,   18, 0),
    ('R3',  'LIB-0006-2', 'member5@library.local',  50, -36,   24, 0),
    ('R4',  'LIB-0009-2', 'member6@library.local',  45, -31,   28, 0),
    ('R5',  'LIB-0010-2', 'member7@library.local',  35, -21,   15, 0),
    ('R6',  'LIB-0012-2', 'member8@library.local',  60, -46,   42, 0),
    ('R7',  'LIB-0014-2', 'member1@library.local',  70, -56,   54, 0),
    -- Returned on time.
    ('R1',  'LIB-0002-3', 'member12@library.local', 15,  -1,    1, 0),
    ('R8',  'LIB-0001-2', 'member9@library.local',  80, -66,   70, 0),
    ('R9',  'LIB-0001-3', 'member13@library.local', 62, -48,   52, 0),
    ('R10', 'LIB-0007-2', 'member1@library.local',  85, -71,   75, 0),
    ('R11', 'LIB-0007-2', 'member10@library.local', 40, -26,   30, 0),
    ('R12', 'LIB-0011-2', 'member2@library.local',  55, -41,   44, 0),
    ('R13', 'LIB-0011-3', 'member14@library.local', 30, -16,   20, 0),
    ('R14', 'LIB-0006-3', 'member15@library.local', 33, -19,   21, 0),
    ('R15', 'LIB-0017-2', 'member11@library.local', 48, -34,   36, 0),
    ('R16', 'LIB-0018-1', 'member12@library.local', 66, -52,   58, 0),
    ('R17', 'LIB-0008-2', 'member13@library.local', 25, -11,   14, 0),
    ('R18', 'LIB-0020-1', 'member2@library.local',  75, -61,   63, 0),
    ('R19', 'LIB-0004-2', 'member9@library.local',  38, -24,   27, 0),
    ('R20', 'LIB-0013-2', 'member10@library.local', 22,  -8,   10, 0),
    ('R21', 'LIB-0016-1', 'member4@library.local',  90, -76,   80, 0),
    ('R22', 'LIB-0001-1', 'member15@library.local', 28, -14,   16, 0),
    ('R23', 'LIB-0003-1', 'member14@library.local', 58, -44,   47, 0),
    ('R24', 'LIB-0002-1', 'member3@library.local', 100, -86,   88, 0),
    ('R25', 'LIB-0012-1', 'member6@library.local',  40, -12,   13, 1);

INSERT INTO loans (copy_id, member_id, issued_by, checkout_at, due_date, returned_at, returned_to, renew_count,
                   status, created_at, updated_at)
SELECT c.id,
       u.id,
       @librarian,
       TIMESTAMP(DATE_SUB(@today, INTERVAL l.out_days DAY), '02:00:00'),
       DATE_ADD(@today, INTERVAL l.due_days DAY),
       IF(l.back IS NULL, NULL, TIMESTAMP(DATE_SUB(@today, INTERVAL l.back DAY), '08:30:00')),
       IF(l.back IS NULL, NULL, @librarian),
       l.renewals,
       IF(l.back IS NULL, 'ACTIVE', 'RETURNED'),
       TIMESTAMP(DATE_SUB(@today, INTERVAL l.out_days DAY), '02:00:00'),
       TIMESTAMP(DATE_SUB(@today, INTERVAL COALESCE(l.back, l.out_days) DAY), '08:30:00')
FROM demo_loans l
JOIN book_copies c ON c.barcode = l.barcode
JOIN users u ON u.email = l.member
ORDER BY l.out_days DESC;

-- Finds a demo loan by its ref: the copy and checkout time are unique among the rows above.
CREATE TEMPORARY TABLE demo_loan_ids AS
SELECT l.ref, lo.id AS loan_id, lo.member_id, lo.due_date, lo.returned_at
FROM demo_loans l
JOIN book_copies c ON c.barcode = l.barcode
JOIN loans lo ON lo.copy_id = c.id
             AND lo.checkout_at = TIMESTAMP(DATE_SUB(@today, INTERVAL l.out_days DAY), '02:00:00');

-- Copy status follows the loans, holds and the two copies taken out of circulation.
UPDATE book_copies c
JOIN demo_loans l ON l.barcode = c.barcode AND l.back IS NULL
SET c.status = 'ON_LOAN', c.updated_at = @now;

UPDATE book_copies SET status = 'ON_HOLD', updated_at = @now WHERE barcode = 'LIB-0002-3';
UPDATE book_copies SET status = 'LOST', updated_at = @now WHERE barcode = 'LIB-0007-3';
UPDATE book_copies SET status = 'DAMAGED', updated_at = @now WHERE barcode = 'LIB-0010-3';

-- ---------------------------------------------------------------------------------------------------
-- Fines for the late returns: one day late = 5,000 VND (the fine.per.day setting).
-- ---------------------------------------------------------------------------------------------------

CREATE TEMPORARY TABLE demo_fines (
    ref           VARCHAR(5),
    status        VARCHAR(20),
    waive_reason  VARCHAR(255)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

INSERT INTO demo_fines VALUES
    ('R2', 'UNPAID', NULL),
    ('R3', 'UNPAID', NULL),
    ('R4', 'PAID',   NULL),
    ('R5', 'UNPAID', NULL),
    ('R6', 'WAIVED', 'First late return; the book came back in good condition'),
    ('R7', 'PAID',   NULL);

INSERT INTO fines (loan_id, member_id, days_overdue, amount, status, waived_by, waive_reason, created_at, updated_at)
SELECT i.loan_id,
       i.member_id,
       DATEDIFF(DATE(CONVERT_TZ(i.returned_at, '+00:00', '+07:00')), i.due_date),
       DATEDIFF(DATE(CONVERT_TZ(i.returned_at, '+00:00', '+07:00')), i.due_date) * 5000,
       f.status,
       IF(f.status = 'WAIVED', @admin, NULL),
       f.waive_reason,
       i.returned_at,
       IF(f.status = 'UNPAID', i.returned_at, DATE_ADD(i.returned_at, INTERVAL 1 DAY))
FROM demo_fines f
JOIN demo_loan_ids i ON i.ref = f.ref;

-- Full payments for the PAID fines, and a part payment on member7's fine.
INSERT INTO fine_payments (fine_id, amount, method, received_by, paid_at)
SELECT fi.id,
       IF(i.ref = 'R5', 10000, fi.amount),
       IF(i.ref = 'R5', 'TRANSFER', 'CASH'),
       @librarian,
       DATE_ADD(i.returned_at, INTERVAL 1 DAY)
FROM demo_loan_ids i
JOIN fines fi ON fi.loan_id = i.loan_id
WHERE i.ref IN ('R4', 'R5', 'R7');

-- ---------------------------------------------------------------------------------------------------
-- Holds. Pickup window: 3 days (the hold.pickup.days setting).
-- ---------------------------------------------------------------------------------------------------

INSERT INTO reservations (book_id, member_id, copy_id, status, ready_at, expires_at, created_at, updated_at)
SELECT bk.id,
       u.id,
       (SELECT c.id FROM book_copies c WHERE c.barcode = h.barcode),
       h.status,
       IF(h.ready IS NULL, NULL, TIMESTAMP(DATE_SUB(@today, INTERVAL h.ready DAY), '08:30:00')),
       IF(h.ready IS NULL, NULL, DATE_ADD(DATE_SUB(@today, INTERVAL h.ready DAY), INTERVAL 3 DAY)),
       TIMESTAMP(DATE_SUB(@today, INTERVAL h.placed DAY), '03:00:00'),
       TIMESTAMP(DATE_SUB(@today, INTERVAL COALESCE(h.closed, h.ready, h.placed) DAY), '03:00:00')
FROM (SELECT '9780132350884' AS isbn, 'member1@library.local' AS member, NULL AS barcode, 'PENDING' AS status,
             3 AS placed, NULL AS ready, NULL AS closed
      UNION ALL SELECT '9780132350884', 'member11@library.local', NULL, 'PENDING', 2, NULL, NULL
      UNION ALL SELECT '9780134685991', 'member1@library.local', 'LIB-0002-3', 'READY', 5, 1, NULL
      UNION ALL SELECT '9780062316097', 'member1@library.local', 'LIB-0011-1', 'FULFILLED', 30, 27, 26
      UNION ALL SELECT '9780747532699', 'member13@library.local', 'LIB-0007-2', 'EXPIRED', 50, 45, 41
      UNION ALL SELECT '9780062315007', 'member6@library.local', NULL, 'CANCELLED', 20, NULL, 18) h
JOIN books bk ON bk.isbn = h.isbn
JOIN users u ON u.email = h.member;

-- ---------------------------------------------------------------------------------------------------
-- Notifications the nightly jobs would have sent (same wording), so the jobs do not send them again.
-- ---------------------------------------------------------------------------------------------------

INSERT INTO notifications (user_id, type, message, loan_id, reservation_id, read_at, created_at)
SELECT i.member_id,
       n.type,
       CONCAT('Your loan for "', b.title, '" ',
              IF(n.type = 'DUE_SOON', CONCAT('is due on ', i.due_date, '.'),
                 CONCAT('was due on ', i.due_date, ' and is now overdue.'))),
       i.loan_id,
       NULL,
       IF(n.read_days IS NULL, NULL, TIMESTAMP(DATE_SUB(@today, INTERVAL n.read_days DAY), '04:00:00')),
       TIMESTAMP(DATE_SUB(@today, INTERVAL n.sent_days DAY), '17:10:00')
FROM (SELECT 'A7' AS ref, 'DUE_SOON' AS type, 1 AS sent_days, NULL AS read_days
      UNION ALL SELECT 'A8',  'DUE_SOON', 2, NULL
      UNION ALL SELECT 'A16', 'DUE_SOON', 1, NULL
      UNION ALL SELECT 'A6',  'OVERDUE',  6, 5
      UNION ALL SELECT 'A4',  'OVERDUE', 16, NULL
      UNION ALL SELECT 'A9',  'OVERDUE',  2, NULL) n
JOIN demo_loan_ids i ON i.ref = n.ref
JOIN loans lo ON lo.id = i.loan_id
JOIN book_copies c ON c.id = lo.copy_id
JOIN books b ON b.id = c.book_id;

INSERT INTO notifications (user_id, type, message, loan_id, reservation_id, read_at, created_at)
SELECT r.member_id,
       'HOLD_READY',
       CONCAT('Your hold for "', b.title, '" is ready for pickup until ', r.expires_at, '.'),
       NULL,
       r.id,
       NULL,
       r.ready_at
FROM reservations r
JOIN books b ON b.id = r.book_id
JOIN users u ON u.id = r.member_id
WHERE r.status = 'READY' AND u.email = 'member1@library.local' AND b.isbn = '9780134685991';

-- ---------------------------------------------------------------------------------------------------
-- Reviews (by members who borrowed the book) and wishlists.
-- ---------------------------------------------------------------------------------------------------

INSERT INTO reviews (book_id, member_id, rating, comment, created_at, updated_at)
SELECT b.id, u.id, r.rating, r.comment,
       TIMESTAMP(DATE_SUB(@today, INTERVAL r.days_ago DAY), '10:00:00'),
       TIMESTAMP(DATE_SUB(@today, INTERVAL r.days_ago DAY), '10:00:00')
FROM (SELECT '9780747532699' AS isbn, 'member1@library.local' AS member, 5 AS rating,
             'Đọc một mạch không dừng được.' AS comment, 74 AS days_ago
      UNION ALL SELECT '9780132350884', 'member9@library.local',  5, 'Every developer should read this once.', 69
      UNION ALL SELECT '9780062316097', 'member2@library.local',  4, 'Dễ đọc, nhiều góc nhìn mới về lịch sử.', 43
      UNION ALL SELECT '9780062316097', 'member14@library.local', 5, NULL, 19
      UNION ALL SELECT '9786049876516', 'member12@library.local', 5, 'Nhẹ nhàng và rất tuổi thơ.', 57
      UNION ALL SELECT '9786049876530', 'member2@library.local',  4, NULL, 62
      UNION ALL SELECT '9786049876509', 'member11@library.local', 5, 'Buồn nhưng đẹp.', 35
      UNION ALL SELECT '9780135957059', 'member4@library.local',  4, 'Practical advice, still useful today.', 17
      UNION ALL SELECT '9780201633610', 'member9@library.local',  3, 'Useful, but heavy going in places.', 26
      UNION ALL SELECT '9786041234574', 'member1@library.local',  4, NULL, 53) r
JOIN books b ON b.isbn = r.isbn
JOIN users u ON u.email = r.member
WHERE NOT EXISTS (SELECT 1 FROM reviews x WHERE x.book_id = b.id AND x.member_id = u.id);

INSERT INTO wishlist_items (member_id, book_id, created_at)
SELECT u.id, b.id, TIMESTAMP(DATE_SUB(@today, INTERVAL w.days_ago DAY), '10:00:00')
FROM (SELECT 'member1@library.local' AS member, '9780134757599' AS isbn, 12 AS days_ago
      UNION ALL SELECT 'member1@library.local', '9780061120084', 8
      UNION ALL SELECT 'member1@library.local', '9786045500064', 4
      UNION ALL SELECT 'member2@library.local', '9780062315007', 15) w
JOIN books b ON b.isbn = w.isbn
JOIN users u ON u.email = w.member
WHERE NOT EXISTS (SELECT 1 FROM wishlist_items x WHERE x.member_id = u.id AND x.book_id = b.id);

DROP TEMPORARY TABLE demo_books, demo_book_authors, demo_book_categories, demo_loans, demo_loan_ids, demo_fines;
