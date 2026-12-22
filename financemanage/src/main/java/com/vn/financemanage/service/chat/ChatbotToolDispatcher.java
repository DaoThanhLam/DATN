
package com.vn.financemanage.service.chat;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ChatbotToolDispatcher {

    private final JdbcTemplate jdbcTemplate;

    public ChatbotToolDispatcher(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Điều phối công cụ truy vấn dữ liệu tài chính.
     * Tất cả truy vấn đều giới hạn theo userId.
     */
    public String execute(
            ChatbotToolRegistry.ToolName toolName,
            Long userId) {

        if (toolName == null || userId == null) {
            throw new IllegalArgumentException(
                    "Công cụ hoặc userId không hợp lệ."
            );
        }

        return switch (toolName) {

            case CREATE_TRANSACTION ->
                    "Yêu cầu tạo giao dịch phải được xử lý trực tiếp trong ChatService.";

            case WALLET_BALANCES ->
                    getWalletBalances(userId);

            case MONTHLY_SUMMARY ->
                    getMonthlySummary(userId);

            case CATEGORY_SPENDING ->
                    getCategorySpending(userId);

            case BUDGET_STATUS ->
                    getBudgetStatus(userId);

            case SAVING_GOALS ->
                    getSavingGoals(userId);

            case BUDGET_AND_SAVINGS ->
                    getBudgetStatus(userId)
                    + "\n\n"
                    + getSavingGoals(userId);

            case DEBT_SUMMARY ->
                    getDebtSummary(userId);
        };
    }

    // =====================================================
    // 1. SỐ DƯ CÁC VÍ
    // =====================================================

    private String getWalletBalances(Long userId) {

        List<Map<String, Object>> wallets = jdbcTemplate.queryForList(
                """
                SELECT
                    name,
                    type,
                    balance,
                    is_primary
                FROM wallets
                WHERE user_id = ?
                ORDER BY is_primary DESC, name ASC
                """,
                userId
        );

        if (wallets.isEmpty()) {
            return "Bạn hiện chưa có ví tiền nào trong hệ thống.";
        }

        StringBuilder result = new StringBuilder();

        result.append("SỐ DƯ CÁC VÍ CỦA BẠN\n\n");

        BigDecimal total = BigDecimal.ZERO;

        for (Map<String, Object> wallet : wallets) {

            BigDecimal balance = toBigDecimal(
                    wallet.get("balance")
            );

            total = total.add(balance);

            result.append("- Ví: ")
                    .append(value(wallet.get("name")))
                    .append("\n  Loại ví: ")
                    .append(value(wallet.get("type")))
                    .append("\n  Số dư: ")
                    .append(money(balance));

            if (Boolean.TRUE.equals(wallet.get("is_primary"))) {
                result.append("\n  Ví mặc định: Có");
            }

            result.append("\n\n");
        }

        result.append("TỔNG SỐ DƯ: ")
                .append(money(total));

        return result.toString();
    }

    // =====================================================
    // 2. TỔNG QUAN THU NHẬP VÀ CHI TIÊU THÁNG HIỆN TẠI
    // =====================================================

    private String getMonthlySummary(Long userId) {

        Map<String, Object> data = jdbcTemplate.queryForMap(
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
                            WHEN type = 'INCOME'
                             AND transaction_subtype = 'REFUND'
                            THEN amount
                            ELSE 0
                        END
                    ), 0) AS total_refund

                FROM transactions
                WHERE user_id = ?
                  AND transaction_date >= DATE_FORMAT(CURDATE(), '%Y-%m-01')
                  AND transaction_date < DATE_FORMAT(
                      DATE_ADD(CURDATE(), INTERVAL 1 MONTH),
                      '%Y-%m-01'
                  )
                """,
                userId
        );

        BigDecimal income = toBigDecimal(data.get("total_income"));
        BigDecimal expense = toBigDecimal(data.get("total_expense"));
        BigDecimal refund = toBigDecimal(data.get("total_refund"));

        BigDecimal netExpense = expense.subtract(refund);

        if (netExpense.compareTo(BigDecimal.ZERO) < 0) {
            netExpense = BigDecimal.ZERO;
        }

        BigDecimal difference = income.subtract(netExpense);

        return """
                TỔNG QUAN TÀI CHÍNH THÁNG HIỆN TẠI

                - Tổng thu nhập: %s
                - Tổng chi tiêu: %s
                - Tiền hoàn trả: %s
                - Chi tiêu thực tế sau hoàn tiền: %s
                - Chênh lệch thu nhập và chi tiêu: %s

                Lưu ý: Chi tiêu thực tế được tính bằng tổng chi tiêu trừ tiền hoàn trả.
                """.formatted(
                money(income),
                money(expense),
                money(refund),
                money(netExpense),
                money(difference)
        );
    }

    // =====================================================
    // 3. CHI TIÊU THEO DANH MỤC
    // =====================================================

    private String getCategorySpending(Long userId) {

        List<Map<String, Object>> categories = jdbcTemplate.queryForList(
                """
                SELECT
                    c.name AS category_name,

                    SUM(
                        CASE
                            WHEN t.type = 'EXPENSE'
                            THEN t.amount

                            WHEN t.type = 'INCOME'
                             AND t.transaction_subtype = 'REFUND'
                            THEN -t.amount

                            ELSE 0
                        END
                    ) AS total_spent

                FROM transactions t

                LEFT JOIN transactions original
                    ON t.transaction_subtype = 'REFUND'
                   AND original.id = t.related_transaction_id
                   AND original.user_id = t.user_id

                JOIN categories c
                    ON c.id = CASE
                        WHEN t.transaction_subtype = 'REFUND'
                        THEN original.category_id
                        ELSE t.category_id
                    END

                WHERE t.user_id = ?
                  AND (
                      t.type = 'EXPENSE'
                      OR (
                          t.type = 'INCOME'
                          AND t.transaction_subtype = 'REFUND'
                      )
                  )
                  AND t.transaction_date >= DATE_FORMAT(CURDATE(), '%Y-%m-01')
                  AND t.transaction_date < DATE_FORMAT(
                      DATE_ADD(CURDATE(), INTERVAL 1 MONTH),
                      '%Y-%m-01'
                  )

                GROUP BY c.id, c.name
                HAVING SUM(
                    CASE
                        WHEN t.type = 'EXPENSE' THEN t.amount
                        WHEN t.type = 'INCOME'
                         AND t.transaction_subtype = 'REFUND' THEN -t.amount
                        ELSE 0
                    END
                ) > 0

                ORDER BY total_spent DESC
                """,
                userId
        );

        if (categories.isEmpty()) {
            return "Bạn chưa có khoản chi tiêu nào được ghi nhận trong tháng này.";
        }

        StringBuilder result = new StringBuilder();

        result.append("CHI TIÊU THEO DANH MỤC TRONG THÁNG NÀY\n\n");

        BigDecimal total = BigDecimal.ZERO;
        int index = 1;

        for (Map<String, Object> category : categories) {

            BigDecimal amount = toBigDecimal(
                    category.get("total_spent")
            );

            total = total.add(amount);

            result.append(index++)
                    .append(". ")
                    .append(value(category.get("category_name")))
                    .append(": ")
                    .append(money(amount))
                    .append("\n");
        }

        result.append("\nTổng chi tiêu thực tế: ")
                .append(money(total));

        result.append("\nDanh mục có mức chi tiêu cao nhất: ")
                .append(value(categories.get(0).get("category_name")));

        return result.toString();
    }

    // =====================================================
    // 4. TÌNH TRẠNG NGÂN SÁCH
    // =====================================================

    private String getBudgetStatus(Long userId) {

        List<Map<String, Object>> budgets = jdbcTemplate.queryForList(
                """
                SELECT
                    b.id,
                    b.amount,
                    b.start_date,
                    b.end_date,
                    c.name AS category_name,

                    COALESCE((
                        SELECT SUM(
                            CASE
                                WHEN t.type = 'EXPENSE'
                                THEN t.amount

                                WHEN t.type = 'INCOME'
                                 AND t.transaction_subtype = 'REFUND'
                                THEN -t.amount

                                ELSE 0
                            END
                        )

                        FROM transactions t

                        LEFT JOIN transactions original
                            ON t.transaction_subtype = 'REFUND'
                           AND original.id = t.related_transaction_id
                           AND original.user_id = t.user_id

                        WHERE t.user_id = b.user_id

                          AND (
                              (
                                  t.type = 'EXPENSE'
                                  AND t.category_id = b.category_id
                              )
                              OR
                              (
                                  t.type = 'INCOME'
                                  AND t.transaction_subtype = 'REFUND'
                                  AND original.category_id = b.category_id
                              )
                          )

                          AND t.transaction_date
                              BETWEEN b.start_date AND b.end_date

                    ), 0) AS actual_spent

                FROM budgets b

                LEFT JOIN categories c
                    ON c.id = b.category_id

                WHERE b.user_id = ?
                  AND b.start_date <= LAST_DAY(CURDATE())
                  AND b.end_date >= DATE_FORMAT(CURDATE(), '%Y-%m-01')

                ORDER BY b.start_date DESC
                """,
                userId
        );

        if (budgets.isEmpty()) {
            return "Bạn hiện chưa thiết lập ngân sách nào trong khoảng thời gian tháng này.";
        }

        StringBuilder result = new StringBuilder();

        result.append("TÌNH TRẠNG NGÂN SÁCH\n\n");

        for (Map<String, Object> budget : budgets) {

            BigDecimal limit = toBigDecimal(
                    budget.get("amount")
            );

            BigDecimal spent = toBigDecimal(
                    budget.get("actual_spent")
            );

            BigDecimal remaining = limit.subtract(spent);

            BigDecimal percentage = BigDecimal.ZERO;

            if (limit.compareTo(BigDecimal.ZERO) > 0) {
                percentage = spent
                        .multiply(BigDecimal.valueOf(100))
                        .divide(
                                limit,
                                2,
                                java.math.RoundingMode.HALF_UP
                        );
            }

            result.append("- Danh mục: ")
                    .append(value(budget.get("category_name")))
                    .append("\n  Ngân sách: ")
                    .append(money(limit))
                    .append("\n  Đã sử dụng: ")
                    .append(money(spent))
                    .append("\n  Còn lại: ")
                    .append(money(remaining))
                    .append("\n  Tỷ lệ sử dụng: ")
                    .append(percentage)
                    .append("%");

            if (remaining.compareTo(BigDecimal.ZERO) < 0) {
                result.append("\n  Trạng thái: Đã vượt ngân sách");
            } else {
                result.append("\n  Trạng thái: Chưa vượt ngân sách");
            }

            result.append("\n\n");
        }

        return result.toString();
    }

    // =====================================================
    // 5. MỤC TIÊU TIẾT KIỆM
    // =====================================================

    private String getSavingGoals(Long userId) {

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
                        SELECT SUM(con.amount)
                        FROM saving_goal_contributions con
                        WHERE con.saving_goal_id = g.id
                          AND con.status = 'HELD'
                    ), 0) AS current_amount

                FROM saving_goals g

                WHERE g.user_id = ?
                  AND g.status <> 'CANCELLED'

                ORDER BY g.created_at DESC
                """,
                userId
        );

        if (goals.isEmpty()) {
            return "Bạn hiện chưa có mục tiêu tiết kiệm nào đang được theo dõi.";
        }

        StringBuilder result = new StringBuilder();

        result.append("TÌNH HÌNH CÁC MỤC TIÊU TIẾT KIỆM\n\n");

        for (Map<String, Object> goal : goals) {

            BigDecimal target = toBigDecimal(
                    goal.get("target_amount")
            );

            BigDecimal current = toBigDecimal(
                    goal.get("current_amount")
            );

            BigDecimal remaining = target.subtract(current);

            if (remaining.compareTo(BigDecimal.ZERO) < 0) {
                remaining = BigDecimal.ZERO;
            }

            BigDecimal percentage = BigDecimal.ZERO;

            if (target.compareTo(BigDecimal.ZERO) > 0) {
                percentage = current
                        .multiply(BigDecimal.valueOf(100))
                        .divide(
                                target,
                                2,
                                java.math.RoundingMode.HALF_UP
                        );
            }

            result.append("- Mục tiêu: ")
                    .append(value(goal.get("name")))
                    .append("\n  Loại mục tiêu: ")
                    .append(value(goal.get("goal_type")))
                    .append("\n  Trạng thái: ")
                    .append(value(goal.get("status")))
                    .append("\n  Số tiền mục tiêu: ")
                    .append(money(target))
                    .append("\n  Đã tích lũy: ")
                    .append(money(current))
                    .append("\n  Còn thiếu: ")
                    .append(money(remaining))
                    .append("\n  Tiến độ: ")
                    .append(percentage)
                    .append("%")
                    .append("\n  Hạn hoàn thành: ")
                    .append(value(goal.get("deadline")))
                    .append("\n\n");
        }

        return result.toString();
    }

    // =====================================================
    // 6. TÌNH HÌNH CÁC KHOẢN NỢ
    // =====================================================

    private String getDebtSummary(Long userId) {

        List<Map<String, Object>> debts = jdbcTemplate.queryForList(
                """
                SELECT
                    d.id,
                    d.direction,
                    d.person_name,
                    d.original_amount,
                    d.start_date,
                    d.deadline,
                    d.description,
                    d.status,

                    COALESCE((
                        SELECT SUM(dp.amount)
                        FROM debt_payments dp
                        WHERE dp.debt_id = d.id
                    ), 0) AS paid_amount

                FROM debts d

                WHERE d.user_id = ?
                  AND d.status <> 'CANCELLED'

                ORDER BY d.start_date DESC
                """,
                userId
        );

        if (debts.isEmpty()) {
            return "Bạn hiện chưa có khoản nợ hoặc khoản cho vay nào được ghi nhận.";
        }

        StringBuilder result = new StringBuilder();

        result.append("TÌNH HÌNH CÁC KHOẢN NỢ\n\n");

        BigDecimal totalBorrowed = BigDecimal.ZERO;
        BigDecimal totalLent = BigDecimal.ZERO;

        for (Map<String, Object> debt : debts) {

            BigDecimal original = toBigDecimal(
                    debt.get("original_amount")
            );

            BigDecimal paid = toBigDecimal(
                    debt.get("paid_amount")
            );

            BigDecimal remaining = original.subtract(paid);

            if (remaining.compareTo(BigDecimal.ZERO) < 0) {
                remaining = BigDecimal.ZERO;
            }

            String direction = value(debt.get("direction"));

            if ("BORROWED".equals(direction)) {
                totalBorrowed = totalBorrowed.add(remaining);
            } else if ("LENT".equals(direction)) {
                totalLent = totalLent.add(remaining);
            }

            result.append("- Người liên quan: ")
                    .append(value(debt.get("person_name")))
                    .append("\n  Loại khoản nợ: ")
                    .append("BORROWED".equals(direction)
                            ? "Bạn đang nợ"
                            : "Bạn cho vay")
                    .append("\n  Số tiền ban đầu: ")
                    .append(money(original))
                    .append("\n  Đã thanh toán: ")
                    .append(money(paid))
                    .append("\n  Còn lại: ")
                    .append(money(remaining))
                    .append("\n  Trạng thái: ")
                    .append(value(debt.get("status")))
                    .append("\n  Hạn thanh toán: ")
                    .append(value(debt.get("deadline")))
                    .append("\n\n");
        }

        result.append("TỔNG HỢP:")
                .append("\n- Tổng tiền bạn còn phải trả: ")
                .append(money(totalBorrowed))
                .append("\n- Tổng tiền người khác còn phải trả bạn: ")
                .append(money(totalLent));

        return result.toString();
    }

    // =====================================================
    // HÀM HỖ TRỢ
    // =====================================================

    private BigDecimal toBigDecimal(Object value) {

        if (value == null) {
            return BigDecimal.ZERO;
        }

        if (value instanceof BigDecimal decimal) {
            return decimal;
        }

        return new BigDecimal(value.toString());
    }

    private String money(BigDecimal amount) {

        NumberFormat formatter =
        NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));

        formatter.setMaximumFractionDigits(2);
        formatter.setMinimumFractionDigits(0);

        return formatter.format(amount) + " VNĐ";
    }

    private String value(Object object) {
        return object == null ? "Không có" : object.toString();
    }
}
