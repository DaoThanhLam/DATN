package com.vn.financemanage.service.chat;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AiContextService {

    private final JdbcTemplate jdbcTemplate;

    private final NumberFormat currencyFormat =
            NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));

    public AiContextService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Tìm ID người dùng từ email đăng nhập.
     * Chỉ cho phép tài khoản đang hoạt động.
     */
    public Long findUserIdByEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                    "Không xác định được người dùng đang đăng nhập.");
        }

        List<Long> ids = jdbcTemplate.query(
                """
                SELECT id
                FROM users
                WHERE email = ?
                  AND status = 'ACTIVE'
                """,
                (rs, rowNum) -> rs.getLong("id"),
                email
        );

        if (ids.isEmpty()) {
            throw new IllegalArgumentException(
                    "Tài khoản không tồn tại hoặc không hoạt động.");
        }

        return ids.get(0);
    }

    /**
     * Tổng hợp dữ liệu tài chính của một người dùng
     * thành văn bản gửi cho AI.
     */
    public String buildContext(Long userId) {
        StringBuilder context = new StringBuilder();

        LocalDate today = LocalDate.now();
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate nextMonthStart = monthStart.plusMonths(1);

        context.append("NGÀY HIỆN TẠI: ")
                .append(today)
                .append("\n");

        context.append("DỮ LIỆU TÀI CHÍNH CỦA NGƯỜI DÙNG\n");
        context.append("Tháng đang xem: ")
                .append(monthStart.getMonthValue())
                .append("/")
                .append(monthStart.getYear())
                .append("\n\n");

        appendWallets(context, userId);
        appendMonthlyTransactions(
                context, userId, monthStart, nextMonthStart);
        appendCategorySpending(
                context, userId, monthStart, nextMonthStart);
        appendBudgets(context, userId, monthStart, nextMonthStart);
        appendSavingGoals(context, userId);
        appendDebts(context, userId);

        return context.toString();
    }

    /**
     * 1. Số dư ví.
     * Sử dụng wallets.balance theo cấu trúc database.
     */
    private void appendWallets(
            StringBuilder context, Long userId) {

        context.append("1. CÁC VÍ VÀ SỐ DƯ\n");

        List<Map<String, Object>> wallets = jdbcTemplate.queryForList(
                """
                SELECT name, type, balance, is_primary
                FROM wallets
                WHERE user_id = ?
                ORDER BY is_primary DESC, name
                """,
                userId
        );

        if (wallets.isEmpty()) {
            context.append("Người dùng chưa có ví.\n\n");
            return;
        }

        BigDecimal total = BigDecimal.ZERO;

        for (Map<String, Object> wallet : wallets) {
            BigDecimal balance = toBigDecimal(wallet.get("balance"));
            total = total.add(balance);

            context.append("- Ví: ")
                    .append(value(wallet.get("name")))
                    .append(" | Loại: ")
                    .append(value(wallet.get("type")))
                    .append(" | Số dư: ")
                    .append(money(balance));

            if (Boolean.TRUE.equals(wallet.get("is_primary"))) {
                context.append(" | Ví chính");
            }

            context.append("\n");
        }

        context.append("Tổng số dư các ví: ")
                .append(money(total))
                .append("\n\n");
    }

    /**
     * 2. Tổng thu, chi và hoàn tiền trong tháng.
     *
     * Thu nhập thông thường không bao gồm REFUND.
     * Chi tiêu ròng trong tháng = chi - tiền hoàn nhận trong tháng.
     */
    private void appendMonthlyTransactions(
            StringBuilder context,
            Long userId,
            LocalDate monthStart,
            LocalDate nextMonthStart) {

        context.append("2. TỔNG QUAN THU CHI TRONG THÁNG\n");

        Map<String, Object> result = jdbcTemplate.queryForMap(
                """
                SELECT
                    COALESCE(SUM(
                        CASE
                            WHEN type = 'INCOME'
                             AND transaction_subtype = 'NORMAL'
                            THEN amount
                            ELSE 0
                        END
                    ), 0) AS total_income,

                    COALESCE(SUM(
                        CASE
                            WHEN type = 'EXPENSE'
                            THEN amount
                            ELSE 0
                        END
                    ), 0) AS total_expense,

                    COALESCE(SUM(
                        CASE
                            WHEN transaction_subtype = 'REFUND'
                            THEN amount
                            ELSE 0
                        END
                    ), 0) AS total_refund

                FROM transactions
                WHERE user_id = ?
                  AND transaction_date >= ?
                  AND transaction_date < ?
                """,
                userId, monthStart, nextMonthStart
        );

        BigDecimal income =
                toBigDecimal(result.get("total_income"));

        BigDecimal expense =
                toBigDecimal(result.get("total_expense"));

        BigDecimal refund =
                toBigDecimal(result.get("total_refund"));

        BigDecimal netExpense = expense.subtract(refund);

        context.append("- Thu nhập thông thường: ")
                .append(money(income)).append("\n");

        context.append("- Tổng chi tiêu gốc: ")
                .append(money(expense)).append("\n");

        context.append("- Tiền hoàn lại: ")
                .append(money(refund)).append("\n");

        context.append("- Chi tiêu ròng trong tháng: ")
                .append(money(netExpense)).append("\n\n");
    }

    /**
     * 3. Chi tiêu theo danh mục.
     *
     * Khoản REFUND được tính về danh mục của giao dịch EXPENSE gốc,
     * không dựa vào danh mục của giao dịch hoàn tiền.
     */
    private void appendCategorySpending(
            StringBuilder context,
            Long userId,
            LocalDate monthStart,
            LocalDate nextMonthStart) {

        context.append("3. CHI TIÊU THEO DANH MỤC TRONG THÁNG\n");

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                SELECT
                    c.name AS category_name,
                    SUM(
                        CASE
                            WHEN t.transaction_subtype = 'REFUND'
                                THEN -t.amount
                            ELSE t.amount
                        END
                    ) AS net_spent

                FROM transactions t

                LEFT JOIN transactions original
                    ON original.id = t.related_transaction_id
                   AND t.transaction_subtype = 'REFUND'

                JOIN categories c
                    ON c.id = CASE
                        WHEN t.transaction_subtype = 'REFUND'
                            THEN original.category_id
                        ELSE t.category_id
                    END

                WHERE t.user_id = ?
                  AND t.transaction_date >= ?
                  AND t.transaction_date < ?
                  AND (
                      t.type = 'EXPENSE'
                      OR t.transaction_subtype = 'REFUND'
                  )

                GROUP BY c.id, c.name
                ORDER BY net_spent DESC
                """,
                userId, monthStart, nextMonthStart
        );

        if (rows.isEmpty()) {
            context.append("Chưa có giao dịch chi tiêu trong tháng.\n\n");
            return;
        }

        for (Map<String, Object> row : rows) {
            context.append("- ")
                    .append(value(row.get("category_name")))
                    .append(": ")
                    .append(money(toBigDecimal(row.get("net_spent"))))
                    .append("\n");
        }

        context.append("\n");
    }

    /**
     * 4. Ngân sách và số tiền đã sử dụng.
     * Refund được trừ vào danh mục của giao dịch chi gốc.
     */
    private void appendBudgets(
            StringBuilder context,
            Long userId,
            LocalDate monthStart,
            LocalDate nextMonthStart) {

        context.append("4. NGÂN SÁCH\n");

        List<Map<String, Object>> budgets = jdbcTemplate.queryForList(
                """
                SELECT
                    c.name AS category_name,
                    b.amount AS budget_amount,
                    b.start_date,
                    b.end_date,

                    COALESCE((
                        SELECT SUM(
                            CASE
                                WHEN t.transaction_subtype = 'REFUND'
                                    THEN -t.amount
                                ELSE t.amount
                            END
                        )
                        FROM transactions t

                        LEFT JOIN transactions original
                            ON original.id = t.related_transaction_id
                           AND t.transaction_subtype = 'REFUND'

                        WHERE t.user_id = b.user_id
                          AND t.transaction_date >= b.start_date
                          AND t.transaction_date <= b.end_date
                          AND (
                              (
                                  t.type = 'EXPENSE'
                                  AND t.category_id = b.category_id
                              )
                              OR
                              (
                                  t.transaction_subtype = 'REFUND'
                                  AND original.category_id = b.category_id
                              )
                          )
                    ), 0) AS actual_spent

                FROM budgets b
                JOIN categories c ON c.id = b.category_id

                WHERE b.user_id = ?
                  AND b.start_date < ?
                  AND b.end_date >= ?

                ORDER BY b.end_date
                """,
                userId, nextMonthStart, monthStart
        );

        if (budgets.isEmpty()) {
            context.append("Không có ngân sách áp dụng cho tháng này.\n\n");
            return;
        }

        for (Map<String, Object> budget : budgets) {
            BigDecimal limit =
                    toBigDecimal(budget.get("budget_amount"));

            BigDecimal spent =
                    toBigDecimal(budget.get("actual_spent"));

            BigDecimal remaining = limit.subtract(spent);

            context.append("- Danh mục: ")
                    .append(value(budget.get("category_name")))
                    .append(" | Hạn mức: ")
                    .append(money(limit))
                    .append(" | Đã sử dụng: ")
                    .append(money(spent))
                    .append(" | Còn lại: ")
                    .append(money(remaining))
                    .append(" | Thời gian: ")
                    .append(budget.get("start_date"))
                    .append(" đến ")
                    .append(budget.get("end_date"))
                    .append("\n");
        }

        context.append("\n");
    }

    /**
     * 5. Mục tiêu tiết kiệm.
     * Số tiền hiện có = SUM(contributions có trạng thái HELD).
     */
    private void appendSavingGoals(
            StringBuilder context, Long userId) {

        context.append("5. MỤC TIÊU TIẾT KIỆM\n");

        List<Map<String, Object>> goals = jdbcTemplate.queryForList(
                """
                SELECT
                    g.id,
                    g.name,
                    g.goal_type,
                    g.target_amount,
                    g.start_date,
                    g.deadline,
                    g.frequency,
                    g.planned_amount,
                    g.status,

                    COALESCE((
                        SELECT SUM(sc.amount)
                        FROM saving_goal_contributions sc
                        WHERE sc.saving_goal_id = g.id
                          AND sc.status = 'HELD'
                    ), 0) AS current_amount

                FROM saving_goals g
                WHERE g.user_id = ?
                  AND g.status <> 'CANCELLED'
                ORDER BY g.deadline
                """,
                userId
        );

        if (goals.isEmpty()) {
            context.append("Chưa có mục tiêu tiết kiệm.\n\n");
            return;
        }

        for (Map<String, Object> goal : goals) {
            BigDecimal target =
                    toBigDecimal(goal.get("target_amount"));

            BigDecimal current =
                    toBigDecimal(goal.get("current_amount"));

            BigDecimal remaining = target.subtract(current);

            context.append("- ")
                    .append(value(goal.get("name")))
                    .append(" | Loại: ")
                    .append(value(goal.get("goal_type")))
                    .append(" | Trạng thái: ")
                    .append(value(goal.get("status")))
                    .append(" | Mục tiêu: ")
                    .append(money(target))
                    .append(" | Đã góp và còn trong hũ: ")
                    .append(money(current))
                    .append(" | Còn thiếu: ")
                    .append(money(remaining))
                    .append(" | Hạn hoàn thành: ")
                    .append(goal.get("deadline"))
                    .append(" | Kế hoạch góp mỗi kỳ: ")
                    .append(money(toBigDecimal(goal.get("planned_amount"))))
                    .append(" | Tần suất: ")
                    .append(value(goal.get("frequency")))
                    .append("\n");
        }

        context.append("\n");
    }

    /**
     * 6. Công nợ.
     * Số còn lại = original_amount - tổng debt_payments.
     */
    private void appendDebts(
            StringBuilder context, Long userId) {

        context.append("6. CÔNG NỢ\n");

        List<Map<String, Object>> debts = jdbcTemplate.queryForList(
                """
                SELECT
                    d.id,
                    d.direction,
                    d.person_name,
                    d.original_amount,
                    d.start_date,
                    d.deadline,
                    d.status,

                    COALESCE((
                        SELECT SUM(dp.amount)
                        FROM debt_payments dp
                        WHERE dp.debt_id = d.id
                    ), 0) AS paid_amount

                FROM debts d
                WHERE d.user_id = ?
                  AND d.status <> 'CANCELLED'
                ORDER BY d.deadline
                """,
                userId
        );

        if (debts.isEmpty()) {
            context.append("Không có khoản nợ cần theo dõi.\n\n");
            return;
        }

        for (Map<String, Object> debt : debts) {
            BigDecimal original =
                    toBigDecimal(debt.get("original_amount"));

            BigDecimal paid =
                    toBigDecimal(debt.get("paid_amount"));

            BigDecimal remaining = original.subtract(paid);

            if (remaining.signum() < 0) {
                remaining = BigDecimal.ZERO;
            }

            String direction = value(debt.get("direction"));

            String description = "BORROWED".equals(direction)
                    ? "Mình nợ người khác"
                    : "Người khác nợ mình";

            context.append("- ")
                    .append(value(debt.get("person_name")))
                    .append(" | ")
                    .append(description)
                    .append(" | Trạng thái: ")
                    .append(value(debt.get("status")))
                    .append(" | Nợ ban đầu: ")
                    .append(money(original))
                    .append(" | Đã thanh toán/thu hồi: ")
                    .append(money(paid))
                    .append(" | Còn lại: ")
                    .append(money(remaining))
                    .append(" | Hạn: ")
                    .append(value(debt.get("deadline")))
                    .append("\n");
        }

        context.append("\n");
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }

        if (value instanceof BigDecimal decimal) {
            return decimal;
        }

        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue());
        }

        return new BigDecimal(value.toString());
    }

    private String money(BigDecimal amount) {
        return currencyFormat.format(amount) + " VNĐ";
    }

    private String value(Object object) {
        return object == null ? "Không có thông tin" : object.toString();
    }
}