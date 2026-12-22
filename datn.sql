-- =========================================================
-- FINANCEMANAGE
-- DATABASE - FINAL VERSION
-- MySQL 8.x
-- =========================================================


CREATE DATABASE personal_expense
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE personal_expense;


-- =========================================================
-- 1. USERS
-- =========================================================

CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    display_name VARCHAR(100) NOT NULL,

    email VARCHAR(255) NOT NULL UNIQUE,

    password VARCHAR(255) NOT NULL,

    gender VARCHAR(20),

    phone VARCHAR(20),

    avatar VARCHAR(500),

    role ENUM('USER', 'ADMIN')
        NOT NULL DEFAULT 'USER',

    status ENUM('ACTIVE', 'INACTIVE', 'LOCKED')
        NOT NULL DEFAULT 'ACTIVE',

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP
);


-- =========================================================
-- 2. VERIFICATION TOKENS
-- =========================================================

CREATE TABLE verification_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    user_id BIGINT NOT NULL,

    otp_code VARCHAR(20) NOT NULL,

    purpose ENUM(
        'CHANGE_PASSWORD',
        'FORGOT_PASSWORD'
    ) NOT NULL,

    expires_at DATETIME NOT NULL,

    used BOOLEAN NOT NULL DEFAULT FALSE,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_verification_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE
);


-- =========================================================
-- 3. WALLETS
-- =========================================================
--
-- balance:
--   Số dư thực tế của ví.
--
-- is_primary:
--   Đánh dấu ví chính.
--
-- LƯU Ý:
--   Saving Goal KHÔNG dựa vào is_primary để hoàn tiền.
--   Tiền từ ví nào góp vào mục tiêu thì phải hoàn lại
--   đúng ví đó thông qua saving_goal_contributions.wallet_id.
-- =========================================================

CREATE TABLE wallets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    user_id BIGINT NOT NULL,

    name VARCHAR(100) NOT NULL,

    type ENUM(
        'CASH',
        'BANK',
        'E_WALLET',
        'OTHER'
    ) NOT NULL,

    balance DECIMAL(15,2) NOT NULL DEFAULT 0,

    description VARCHAR(255),

    is_primary BOOLEAN NOT NULL DEFAULT FALSE,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_wallet_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,

    CONSTRAINT chk_wallet_balance
        CHECK (balance >= 0)
);


-- =========================================================
-- 4. CATEGORIES
-- =========================================================

CREATE TABLE categories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    name VARCHAR(100) NOT NULL,

    type ENUM(
        'EXPENSE',
        'INCOME'
    ) NOT NULL,

    icon_url VARCHAR(500),

    color VARCHAR(20),

    status ENUM(
        'ACTIVE',
        'INACTIVE'
    ) NOT NULL DEFAULT 'ACTIVE',

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP
);


-- =========================================================
-- 5. TRANSACTIONS
-- =========================================================
--
-- type:
--   INCOME
--   EXPENSE
--
-- transaction_subtype:
--   NORMAL
--   REFUND
--
-- NORMAL:
--   Giao dịch bình thường.
--
-- REFUND:
--   Khoản tiền hoàn lại cho một khoản chi trước đó.
--
-- related_transaction_id:
--   REFUND phải liên kết đến khoản EXPENSE gốc.
--
-- Ví dụ:
--
-- 100:
--   EXPENSE
--   500.000
--   Ăn uống
--
-- 101:
--   INCOME
--   REFUND
--   250.000
--   related_transaction_id = 100
--
-- Ngân sách sẽ tính:
--
--   500.000 - 250.000 = 250.000
--
-- Các quy tắc phức tạp như:
--   - related transaction phải là EXPENSE
--   - cùng user
--   - refund không vượt số tiền còn được hoàn
--   sẽ xử lý trong TransactionService.
--
-- LƯU Ý:
--   Không thêm debt_id.
--   Quản lý nợ được tách riêng bằng:
--       debts
--       debt_payments
-- =========================================================

CREATE TABLE transactions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    user_id BIGINT NOT NULL,

    wallet_id BIGINT NOT NULL,

    category_id BIGINT NOT NULL,

    type ENUM(
        'INCOME',
        'EXPENSE'
    ) NOT NULL,

    transaction_subtype ENUM(
        'NORMAL',
        'REFUND'
    ) NOT NULL DEFAULT 'NORMAL',

    amount DECIMAL(15,2) NOT NULL,

    description VARCHAR(255),

    transaction_date DATE NOT NULL,

    related_transaction_id BIGINT NULL,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_transaction_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_transaction_wallet
        FOREIGN KEY (wallet_id)
        REFERENCES wallets(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_transaction_category
        FOREIGN KEY (category_id)
        REFERENCES categories(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_transaction_related
        FOREIGN KEY (related_transaction_id)
        REFERENCES transactions(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_transaction_amount
        CHECK (amount > 0),

    -- REFUND bắt buộc là INCOME
    CONSTRAINT chk_refund_type
        CHECK (
            transaction_subtype = 'NORMAL'
            OR type = 'INCOME'
        ),

    -- NORMAL không có transaction gốc
    -- REFUND bắt buộc có transaction gốc
    CONSTRAINT chk_transaction_relation
        CHECK (
            (
                transaction_subtype = 'NORMAL'
                AND related_transaction_id IS NULL
            )
            OR
            (
                transaction_subtype = 'REFUND'
                AND related_transaction_id IS NOT NULL
            )
        )
);


-- =========================================================
-- 6. BUDGETS
-- =========================================================
--
-- Budget là HẠN MỨC CHI của một danh mục trong một khoảng thời gian.
--
-- actual spent KHÔNG lưu trực tiếp trong DB.
--
-- Backend tự tính:
--
--   Tổng EXPENSE
--   -
--   Tổng REFUND của các khoản EXPENSE liên quan
--
-- Ví dụ:
--
--   Chi ăn uống = 500.000
--   Refund      = 250.000
--   Thực chi    = 250.000
--
-- Thu nhập bình thường không ảnh hưởng budget.
-- =========================================================

CREATE TABLE budgets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    user_id BIGINT NOT NULL,

    category_id BIGINT NOT NULL,

    amount DECIMAL(15,2) NOT NULL,

    start_date DATE NOT NULL,

    end_date DATE NOT NULL,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_budget_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_budget_category
        FOREIGN KEY (category_id)
        REFERENCES categories(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_budget_amount
        CHECK (amount > 0),

    CONSTRAINT chk_budget_date
        CHECK (end_date >= start_date),

    -- Không cho tạo trùng cùng danh mục
    -- cùng khoảng thời gian cho cùng user.
    CONSTRAINT uq_budget_period
        UNIQUE (
            user_id,
            category_id,
            start_date,
            end_date
        )
);


-- =========================================================
-- 7. SAVING GOALS
-- =========================================================
--
-- Đây là KẾ HOẠCH MỤC TIÊU.
--
-- Người dùng nhập:
--   - tên mục tiêu
--   - số tiền cần đạt
--   - ngày bắt đầu
--   - deadline
--   - ngày / tuần / tháng
--
-- Backend tự tính:
--   planned_amount
--
-- HỆ THỐNG KHÔNG TỰ ĐỘNG TRỪ TIỀN.
--
-- Người dùng phải chủ động chuyển tiền từ ví vào hũ.
--
-- current_amount:
--   KHÔNG lưu trong DB.
--   Tính bằng SUM(contributions có status = HELD)
--
-- percentage:
--   KHÔNG lưu.
--   = current_amount / target_amount * 100
--
-- remaining_amount:
--   KHÔNG lưu.
--   = target_amount - current_amount
--
-- original_*:
--   giữ kế hoạch ban đầu để so sánh sau này.
-- =========================================================

CREATE TABLE saving_goals (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    user_id BIGINT NOT NULL,

    name VARCHAR(150) NOT NULL,

    goal_type ENUM(
        'SAVING',
        'PURCHASE'
    ) NOT NULL,

    target_amount DECIMAL(15,2) NOT NULL,

    start_date DATE NOT NULL,

    deadline DATE NOT NULL,

    frequency ENUM(
        'DAILY',
        'WEEKLY',
        'MONTHLY'
    ) NOT NULL,

    planned_amount DECIMAL(15,2) NOT NULL,

    -- Kế hoạch ban đầu
    original_deadline DATE NOT NULL,

    original_frequency ENUM(
        'DAILY',
        'WEEKLY',
        'MONTHLY'
    ) NOT NULL,

    original_planned_amount DECIMAL(15,2) NOT NULL,

    description VARCHAR(500),

    status ENUM(
        'ACTIVE',
        'COMPLETED',
        'CANCELLED'
    ) NOT NULL DEFAULT 'ACTIVE',

    completed_at DATETIME NULL,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_goal_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_goal_target_amount
        CHECK (target_amount > 0),

    CONSTRAINT chk_goal_planned_amount
        CHECK (planned_amount > 0),

    CONSTRAINT chk_goal_original_planned_amount
        CHECK (original_planned_amount > 0),

    CONSTRAINT chk_goal_date
        CHECK (deadline >= start_date),

    CONSTRAINT chk_goal_original_date
        CHECK (original_deadline >= start_date),

    -- Nếu COMPLETED thì phải có completed_at.
    -- Nếu chưa COMPLETED thì completed_at phải NULL.
    CONSTRAINT chk_goal_completed_time
        CHECK (
            (
                status = 'COMPLETED'
                AND completed_at IS NOT NULL
            )
            OR
            (
                status <> 'COMPLETED'
                AND completed_at IS NULL
            )
        )
);


-- =========================================================
-- 8. SAVING GOAL PLAN HISTORY
-- =========================================================
--
-- Lưu lịch sử mỗi lần người dùng thay đổi KẾ HOẠCH
-- của mục tiêu tiết kiệm.
--
-- saving_goals:
--   giữ kế hoạch HIỆN TẠI.
--
-- bảng này:
--   giữ LỊCH SỬ KẾ HOẠCH.
--
-- Lưu:
--   - deadline cũ / mới
--   - frequency cũ / mới
--   - planned_amount cũ / mới
--
-- Khi thay đổi kế hoạch:
--
--   remaining =
--       target_amount
--       - SUM(contributions HELD)
--
--   planned_amount mới =
--       remaining / số kỳ còn lại
--
-- Việc tính toán và kiểm tra nghiệp vụ thực hiện ở Service.
-- =========================================================

CREATE TABLE saving_goal_plan_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    saving_goal_id BIGINT NOT NULL,

    old_deadline DATE NOT NULL,

    old_frequency ENUM(
        'DAILY',
        'WEEKLY',
        'MONTHLY'
    ) NOT NULL,

    old_planned_amount DECIMAL(15,2) NOT NULL,

    new_deadline DATE NOT NULL,

    new_frequency ENUM(
        'DAILY',
        'WEEKLY',
        'MONTHLY'
    ) NOT NULL,

    new_planned_amount DECIMAL(15,2) NOT NULL,

    changed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_plan_history_goal
        FOREIGN KEY (saving_goal_id)
        REFERENCES saving_goals(id)
        ON DELETE CASCADE,

    CONSTRAINT chk_old_planned_amount
        CHECK (old_planned_amount > 0),

    CONSTRAINT chk_new_planned_amount
        CHECK (new_planned_amount > 0),

    CONSTRAINT chk_history_deadline
        CHECK (new_deadline >= old_deadline)
);


-- =========================================================
-- 9. SAVING GOAL CONTRIBUTIONS
-- =========================================================
--
-- Đây là TIỀN THỰC TẾ đang nằm trong hũ mục tiêu.
--
-- Ví dụ:
--
-- Ví A -> Hũ: 3.000.000
-- Ví B -> Hũ: 9.000.000
--
-- contributions:
--
-- wallet A = 3.000.000
-- wallet B = 9.000.000
--
-- Khi đạt 100%:
--
-- Ví A +3.000.000
-- Ví B +9.000.000
--
-- KHÔNG gom toàn bộ tiền về một ví.
--
-- status:
--   HELD     = tiền đang trong hũ
--   RETURNED = tiền đã được trả về ví
--
-- contribution KHÔNG bị xóa sau khi hoàn tiền.
-- Giữ lại lịch sử.
-- =========================================================

CREATE TABLE saving_goal_contributions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    saving_goal_id BIGINT NOT NULL,

    wallet_id BIGINT NOT NULL,

    amount DECIMAL(15,2) NOT NULL,

    contribution_date DATE NOT NULL,

    note VARCHAR(255),

    status ENUM(
        'HELD',
        'RETURNED'
    ) NOT NULL DEFAULT 'HELD',

    returned_at DATETIME NULL,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_contribution_goal
        FOREIGN KEY (saving_goal_id)
        REFERENCES saving_goals(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_contribution_wallet
        FOREIGN KEY (wallet_id)
        REFERENCES wallets(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_contribution_amount
        CHECK (amount > 0),

    CONSTRAINT chk_contribution_returned_time
        CHECK (
            (
                status = 'HELD'
                AND returned_at IS NULL
            )
            OR
            (
                status = 'RETURNED'
                AND returned_at IS NOT NULL
            )
        )
);


-- =========================================================
-- 10. DEBTS
-- =========================================================
--
-- QUẢN LÝ KHOẢN VAY / NỢ
--
-- direction:
--
--   BORROWED
--      Mình nợ người khác.
--
--   LENT
--      Người khác nợ mình.
--
-- original_amount:
--   Số tiền nợ ban đầu.
--
-- KHÔNG lưu:
--   remaining_amount
--   paid_amount
--
-- Backend tính số còn lại từ debt_payments.
--
-- wallet_id:
--   Ví liên quan đến khoản nợ ban đầu.
--
-- BORROWED:
--   Ví nhận tiền vay.
--
-- LENT:
--   Ví dùng để cho người khác vay.
--
-- status:
--   ACTIVE
--      Khoản nợ vẫn còn.
--
--   PAID
--      Đã thanh toán / thu hồi đủ.
--
--   CANCELLED
--      Khoản nợ đã hủy.
--
-- completed_at:
--   Có giá trị khi status = PAID.
--
-- LƯU Ý:
--   Debt là module riêng.
--   Không thêm debt_id vào transactions.
--   Không thay đổi logic transactions hiện tại.
-- =========================================================

CREATE TABLE debts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    user_id BIGINT NOT NULL,

    direction ENUM(
        'BORROWED',
        'LENT'
    ) NOT NULL,

    person_name VARCHAR(100) NOT NULL,

    original_amount DECIMAL(15,2) NOT NULL,

    wallet_id BIGINT NOT NULL,

    start_date DATE NOT NULL,

    deadline DATE NULL,

    description VARCHAR(255),

    status ENUM(
        'ACTIVE',
        'PAID',
        'CANCELLED'
    ) NOT NULL DEFAULT 'ACTIVE',

    completed_at DATETIME NULL,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_debt_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_debt_wallet
        FOREIGN KEY (wallet_id)
        REFERENCES wallets(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_debt_amount
        CHECK (original_amount > 0),

    CONSTRAINT chk_debt_deadline
        CHECK (
            deadline IS NULL
            OR deadline >= start_date
        ),

    -- PAID phải có completed_at.
    -- ACTIVE / CANCELLED phải có completed_at = NULL.
    CONSTRAINT chk_debt_completed_time
        CHECK (
            (
                status = 'PAID'
                AND completed_at IS NOT NULL
            )
            OR
            (
                status <> 'PAID'
                AND completed_at IS NULL
            )
        )
);


-- =========================================================
-- 11. DEBT PAYMENTS
-- =========================================================
--
-- LƯU CÁC LẦN THANH TOÁN KHOẢN NỢ.
--
-- Một Debt có thể có nhiều Debt Payment.
--
-- Ví dụ:
--
-- Nợ ban đầu:
--   10.000.000
--
-- Thanh toán:
--   2.000.000
--   3.000.000
--   5.000.000
--
-- Tổng đã thanh toán:
--   10.000.000
--
-- => Debt chuyển sang PAID.
--
-- wallet_id:
--   Ví thực tế được sử dụng ở lần thanh toán này.
--
-- Nếu debt.direction = BORROWED:
--   Payment = mình trả nợ.
--
-- Nếu debt.direction = LENT:
--   Payment = người khác trả nợ cho mình.
--
-- KHÔNG lưu remaining_amount.
--
-- Backend tính:
--
--   remaining =
--       debt.original_amount
--       - SUM(debt_payments.amount)
--
-- Không cho thanh toán vượt quá số nợ còn lại.
-- Việc kiểm tra thực hiện trong DebtService.
--
-- debt_payments không bị xóa khi khoản nợ hoàn tất.
-- Giữ lại lịch sử thanh toán.
-- =========================================================

CREATE TABLE debt_payments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    debt_id BIGINT NOT NULL,

    wallet_id BIGINT NOT NULL,

    amount DECIMAL(15,2) NOT NULL,

    payment_date DATE NOT NULL,

    note VARCHAR(255),

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_debt_payment_debt
        FOREIGN KEY (debt_id)
        REFERENCES debts(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_debt_payment_wallet
        FOREIGN KEY (wallet_id)
        REFERENCES wallets(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_debt_payment_amount
        CHECK (amount > 0)
);


-- =========================================================
-- 12. CHAT LOGS
-- =========================================================

CREATE TABLE chat_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    user_id BIGINT NOT NULL,

    session_id VARCHAR(100) NOT NULL,

    user_message TEXT NOT NULL,

    bot_reply TEXT,

    status ENUM(
        'SUCCESS',
        'FAILED',
        'FALLBACK'
    ) NOT NULL DEFAULT 'SUCCESS',

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_chat_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE
);

-- =========================================================
-- 14. NOTIFICATIONS
-- =========================================================

CREATE TABLE notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    user_id BIGINT NOT NULL,

    title VARCHAR(255) NOT NULL,

    message TEXT NOT NULL,

    type ENUM(
        'BUDGET_WARNING',
        'BUDGET_EXCEEDED',

        'DEBT_UPCOMING',
        'DEBT_DUE_TODAY',
        'DEBT_OVERDUE',
        'DEBT_PAID',

        'SAVING_50_PERCENT',
        'SAVING_80_PERCENT',
        'SAVING_COMPLETED',
        'SAVING_BEHIND_PLAN'
    ) NOT NULL,

    reference_id BIGINT NULL,

    reference_type ENUM(
        'BUDGET',
        'DEBT',
        'SAVING_GOAL'
    ) NULL,

    is_read BOOLEAN NOT NULL DEFAULT FALSE,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_notification_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE
);

CREATE TABLE admin_announcements (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    title VARCHAR(255) NOT NULL,

    message TEXT NOT NULL,

    type ENUM(
        'MAINTENANCE',
        'FEATURE_UPDATE',
        'POLICY',
        'GENERAL'
    ) NOT NULL DEFAULT 'GENERAL',

    created_by BIGINT NOT NULL,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_announcement_admin
        FOREIGN KEY (created_by)
        REFERENCES users(id)
        ON DELETE RESTRICT
);

-- =========================================================
-- 13. INDEXES
-- =========================================================

-- -------------------------
-- USERS
-- -------------------------

CREATE INDEX idx_users_status
ON users(status);


-- -------------------------
-- WALLETS
-- -------------------------

CREATE INDEX idx_wallet_user
ON wallets(user_id);

CREATE INDEX idx_wallet_primary
ON wallets(user_id, is_primary);


-- -------------------------
-- CATEGORIES
-- -------------------------

CREATE INDEX idx_category_type
ON categories(type);

CREATE INDEX idx_category_status
ON categories(status);

CREATE INDEX idx_category_type_status
ON categories(type, status);


-- -------------------------
-- TRANSACTIONS
-- -------------------------

CREATE INDEX idx_transaction_user
ON transactions(user_id);

CREATE INDEX idx_transaction_wallet
ON transactions(wallet_id);

CREATE INDEX idx_transaction_category
ON transactions(category_id);

CREATE INDEX idx_transaction_date
ON transactions(transaction_date);

CREATE INDEX idx_transaction_user_date
ON transactions(user_id, transaction_date);

CREATE INDEX idx_transaction_related
ON transactions(related_transaction_id);

CREATE INDEX idx_transaction_subtype
ON transactions(transaction_subtype);

CREATE INDEX idx_transaction_user_type_date
ON transactions(user_id, type, transaction_date);


-- -------------------------
-- BUDGETS
-- -------------------------

CREATE INDEX idx_budget_user
ON budgets(user_id);

CREATE INDEX idx_budget_category
ON budgets(category_id);

CREATE INDEX idx_budget_date
ON budgets(start_date, end_date);

CREATE INDEX idx_budget_user_category
ON budgets(user_id, category_id);


-- -------------------------
-- SAVING GOALS
-- -------------------------

CREATE INDEX idx_goal_user
ON saving_goals(user_id);

CREATE INDEX idx_goal_status
ON saving_goals(status);

CREATE INDEX idx_goal_deadline
ON saving_goals(deadline);

CREATE INDEX idx_goal_user_status
ON saving_goals(user_id, status);


-- -------------------------
-- SAVING GOAL PLAN HISTORY
-- -------------------------

CREATE INDEX idx_plan_history_goal
ON saving_goal_plan_history(saving_goal_id);

CREATE INDEX idx_plan_history_changed
ON saving_goal_plan_history(changed_at);


-- -------------------------
-- SAVING GOAL CONTRIBUTIONS
-- -------------------------

CREATE INDEX idx_contribution_goal
ON saving_goal_contributions(saving_goal_id);

CREATE INDEX idx_contribution_wallet
ON saving_goal_contributions(wallet_id);

CREATE INDEX idx_contribution_date
ON saving_goal_contributions(contribution_date);

CREATE INDEX idx_contribution_goal_status
ON saving_goal_contributions(
    saving_goal_id,
    status
);

CREATE INDEX idx_contribution_goal_date
ON saving_goal_contributions(
    saving_goal_id,
    contribution_date
);


-- -------------------------
-- DEBTS
-- -------------------------

CREATE INDEX idx_debt_user
ON debts(user_id);

CREATE INDEX idx_debt_wallet
ON debts(wallet_id);

CREATE INDEX idx_debt_status
ON debts(status);

CREATE INDEX idx_debt_direction
ON debts(direction);

CREATE INDEX idx_debt_deadline
ON debts(deadline);

CREATE INDEX idx_debt_user_status
ON debts(
    user_id,
    status
);


-- -------------------------
-- DEBT PAYMENTS
-- -------------------------

CREATE INDEX idx_debt_payment_debt
ON debt_payments(debt_id);

CREATE INDEX idx_debt_payment_wallet
ON debt_payments(wallet_id);

CREATE INDEX idx_debt_payment_date
ON debt_payments(payment_date);

CREATE INDEX idx_debt_payment_debt_date
ON debt_payments(
    debt_id,
    payment_date
);


-- -------------------------
-- CHAT
-- -------------------------

CREATE INDEX idx_chat_user
ON chat_logs(user_id);

CREATE INDEX idx_chat_session
ON chat_logs(session_id);

CREATE INDEX idx_chat_user_session_date
ON chat_logs(
    user_id,
    session_id,
    created_at
);

-- =========================================================
-- INDEXES - NOTIFICATIONS
-- =========================================================

CREATE INDEX idx_notification_user_read
ON notifications(user_id, is_read);

CREATE INDEX idx_notification_created
ON notifications(created_at);

CREATE INDEX idx_notification_reference
ON notifications(reference_type, reference_id);



-- =========================================================
-- 14. KIỂM TRA CSDL
-- =========================================================

SHOW TABLES;


-- =========================================================
-- 15. KIỂM TRA CẤU TRÚC
-- =========================================================

DESCRIBE users;

DESCRIBE wallets;

DESCRIBE categories;

DESCRIBE transactions;

DESCRIBE budgets;

DESCRIBE saving_goals;

DESCRIBE saving_goal_plan_history;

DESCRIBE saving_goal_contributions;

DESCRIBE debts;

DESCRIBE debt_payments;

DESCRIBE chat_logs;

DESCRIBE verification_tokens;


-- =========================================================
-- 16. ĐẶT ADMIN
-- =========================================================
--
-- Chạy câu dưới đây sau khi đã đăng ký tài khoản admin:
--
-- UPDATE users
-- SET role = 'ADMIN',
--     status = 'ACTIVE'
-- WHERE email = 'admin@gmail.com';


-- =========================================================
-- 17. END
-- =========================================================

-- select * from chat_logs
-- select * from wallets
-- select * from users
-- select * from categories
-- select * from notifications
-- select * from verification_tokens
-- select * from admin_announcements
-- select * from saving_goals

-- DELETE FROM categories
-- WHERE id = 9;


-- DELETE FROM chat_logs
-- WHERE user_id = 2;

ALTER TABLE verification_tokens
ADD COLUMN target_email INT NOT NULL DEFAULT 0;

ALTER TABLE verification_tokens
ADD COLUMN attempts INT NOT NULL DEFAULT 0;

ALTER TABLE users
ADD COLUMN pending_email VARCHAR(255) NULL;

-- DESCRIBE notifications;

-- SHOW INDEX FROM notifications;

-- SELECT * FROM notifications;

UPDATE users
SET role = 'ADMIN',
    status = 'ACTIVE'
WHERE email = 'admin@gmail.com';

ALTER TABLE notifications
MODIFY COLUMN type ENUM(
    'BUDGET_WARNING',
    'BUDGET_EXCEEDED',
    'DEBT_UPCOMING',
    'DEBT_DUE_TODAY',
    'DEBT_OVERDUE',
    'DEBT_PAID',
    'SAVING_50_PERCENT',
    'SAVING_80_PERCENT',
    'SAVING_COMPLETED',
    'SAVING_BEHIND_PLAN',
    'TRANSACTION_INCOME',
    'TRANSACTION_EXPENSE'
) NOT NULL;

ALTER TABLE notifications
MODIFY COLUMN reference_type ENUM(
    'BUDGET',
    'DEBT',
    'SAVING_GOAL',
    'TRANSACTION'
) NULL;

ALTER TABLE users
MODIFY COLUMN status ENUM(
    'ACTIVE',
    'INACTIVE',
    'LOCKED',
    'PENDING'
) NOT NULL DEFAULT 'ACTIVE';

SHOW CREATE TABLE users;

ALTER TABLE verification_tokens
MODIFY COLUMN purpose ENUM(
    'CHANGE_PASSWORD',
    'FORGOT_PASSWORD',
    'CHANGE_EMAIL',
    'REGISTER'
) NOT NULL;

ALTER TABLE verification_tokens
MODIFY COLUMN target_email VARCHAR(255) NULL DEFAULT NULL;

