package com.vn.financemanage.service;

import com.vn.financemanage.entity.Budget;
import com.vn.financemanage.entity.Category;
import com.vn.financemanage.entity.Debt;
import com.vn.financemanage.entity.DebtPayment;
import com.vn.financemanage.entity.SavingGoal;
import com.vn.financemanage.entity.SavingGoalContribution;
import com.vn.financemanage.entity.Transaction;
import com.vn.financemanage.entity.User;
import com.vn.financemanage.entity.Wallet;

import com.vn.financemanage.repository.BudgetRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class StatisticsService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private static final BigDecimal HUNDRED =
            BigDecimal.valueOf(100);

    private static final DateTimeFormatter DAY_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM");

    private static final DateTimeFormatter MONTH_FORMAT =
            DateTimeFormatter.ofPattern("MM/yyyy");

    private final TransactionService transactionService;
    private final SavingGoalService savingGoalService;
    private final DebtService debtService;
    private final UserService userService;
    private final BudgetRepository budgetRepository;

    public StatisticsService(
            TransactionService transactionService,
            SavingGoalService savingGoalService,
            DebtService debtService,
            UserService userService,
            BudgetRepository budgetRepository
    ) {
        this.transactionService = transactionService;
        this.savingGoalService = savingGoalService;
        this.debtService = debtService;
        this.userService = userService;
        this.budgetRepository = budgetRepository;
    }

    // =====================================================
    // TỔNG HỢP TẤT CẢ DỮ LIỆU THỐNG KÊ
    // =====================================================

    @Transactional(readOnly = true)
    public Map<String, Object> buildStatistics(
            String email,
            String period,
            LocalDate requestedStart,
            LocalDate requestedEnd
    ) {

        User user = userService.findByEmail(email);

        if (user == null) {
            throw new IllegalArgumentException(
                    "Không tìm thấy tài khoản."
            );
        }

        DateRange range = resolveRange(
                period,
                requestedStart,
                requestedEnd
        );

        // -------------------------------------------------
        // 1. GIAO DỊCH THU / CHI
        // -------------------------------------------------

        List<Transaction> allTransactions =
                transactionService.getTransactions(email);

        List<Transaction> periodTransactions =
                new ArrayList<>();

        BigDecimal totalIncome = ZERO;
        BigDecimal totalExpense = ZERO;

        int incomeCount = 0;
        int expenseCount = 0;

        Map<String, CategoryAccumulator> categoryTotals =
                new HashMap<>();

        for (Transaction transaction : allTransactions) {

            LocalDate transactionDate =
                    transaction.getTransactionDate();

            if (transactionDate == null
                    || transactionDate.isBefore(range.start)
                    || transactionDate.isAfter(range.end)) {
                continue;
            }

            periodTransactions.add(transaction);

            BigDecimal amount = safeAmount(
                    transaction.getAmount()
            );

            if ("INCOME".equals(transaction.getType())) {

                totalIncome = totalIncome.add(amount);
                incomeCount++;

            } else if ("EXPENSE".equals(transaction.getType())) {

                totalExpense = totalExpense.add(amount);
                expenseCount++;

                Category category = transaction.getCategory();

                String categoryName =
                        category != null
                        && category.getName() != null
                        ? category.getName()
                        : "Chưa phân loại";

                String categoryId =
                        category != null
                        && category.getId() != null
                        ? category.getId().toString()
                        : categoryName;

                String color =
                        category != null
                        ? category.getColor()
                        : null;

                CategoryAccumulator accumulator =
                        categoryTotals.get(categoryId);

                if (accumulator == null) {
                    accumulator = new CategoryAccumulator(
                            categoryName,
                            color
                    );

                    categoryTotals.put(
                            categoryId,
                            accumulator
                    );
                }

                accumulator.amount =
                        accumulator.amount.add(amount);

                accumulator.count++;
            }
        }

        // -------------------------------------------------
        // 2. CÁC CHỈ SỐ THU CHI
        // -------------------------------------------------

        BigDecimal netAmount =
                totalIncome.subtract(totalExpense);

        BigDecimal savingRate = ZERO;

        if (totalIncome.compareTo(ZERO) > 0) {
            savingRate = netAmount
                    .multiply(HUNDRED)
                    .divide(
                            totalIncome,
                            2,
                            RoundingMode.HALF_UP
                    );
        }

        // Số ngày thực tế đã trôi qua trong kỳ,
        // không tính các ngày tương lai khi chọn khoảng tùy chỉnh.
        LocalDate today = LocalDate.now();

        LocalDate averageEnd =
                range.end.isAfter(today)
                ? today
                : range.end;

        long elapsedDays = averageEnd.isBefore(range.start)
                ? 0
                : ChronoUnit.DAYS.between(
                        range.start,
                        averageEnd
                ) + 1;

        BigDecimal averageDailyExpense = ZERO;

        if (elapsedDays > 0) {
            averageDailyExpense = totalExpense.divide(
                    BigDecimal.valueOf(elapsedDays),
                    2,
                    RoundingMode.HALF_UP
            );
        }

        // -------------------------------------------------
        // 3. CƠ CẤU CHI TIÊU THEO CATEGORY
        // -------------------------------------------------

        List<CategoryStatistic> categoryStats =
                new ArrayList<>();

        for (CategoryAccumulator accumulator
                : categoryTotals.values()) {

            BigDecimal percentage = ZERO;

            if (totalExpense.compareTo(ZERO) > 0) {
                percentage = accumulator.amount
                        .multiply(HUNDRED)
                        .divide(
                                totalExpense,
                                2,
                                RoundingMode.HALF_UP
                        );
            }

            categoryStats.add(
                    new CategoryStatistic(
                            accumulator.name,
                            accumulator.color,
                            accumulator.amount,
                            percentage,
                            accumulator.count
                    )
            );
        }

        categoryStats.sort(
                Comparator.comparing(
                        CategoryStatistic::getAmount,
                        Comparator.reverseOrder()
                )
        );

        List<String> categoryChartLabels =
                new ArrayList<>();

        List<BigDecimal> categoryChartValues =
                new ArrayList<>();

        List<String> categoryChartColors =
                new ArrayList<>();

        for (int i = 0; i < categoryStats.size(); i++) {

            CategoryStatistic item = categoryStats.get(i);

            categoryChartLabels.add(item.getName());
            categoryChartValues.add(item.getAmount());

            String color = item.getColor();

            if (color == null || color.trim().isEmpty()) {
                color = defaultCategoryColor(i);
            }

            categoryChartColors.add(color);
        }

        // -------------------------------------------------
        // 4. DỮ LIỆU BIỂU ĐỒ THEO THỜI GIAN
        // -------------------------------------------------

        ChartData chartData = buildChart(
                range,
                periodTransactions
        );

        // -------------------------------------------------
        // 5. SỐ DƯ WALLET HIỆN TẠI
        // -------------------------------------------------

        List<Wallet> wallets =
                transactionService.getWallets(email);

        BigDecimal totalWalletBalance = ZERO;

        for (Wallet wallet : wallets) {
            if (wallet.getBalance() != null) {
                totalWalletBalance =
                        totalWalletBalance.add(
                                wallet.getBalance()
                        );
            }
        }

        // -------------------------------------------------
        // 6. SAVING GOAL VÀ CONTRIBUTION
        // -------------------------------------------------

        List<SavingGoal> goals =
                savingGoalService.getGoals(email);

        int activeGoalCount = 0;
        int completedGoalCount = 0;

        BigDecimal heldGoalAmount = ZERO;
        BigDecimal contributionsInPeriod = ZERO;

        int contributionsCountInPeriod = 0;

        for (SavingGoal goal : goals) {

            if ("ACTIVE".equals(goal.getStatus())) {

                activeGoalCount++;

                heldGoalAmount = heldGoalAmount.add(
                        safeAmount(
                                savingGoalService.getCurrentAmount(
                                        goal.getId(),
                                        email
                                )
                        )
                );

            } else if ("COMPLETED".equals(goal.getStatus())) {

                completedGoalCount++;
            }

            // Lịch sử góp tiền trong kỳ.
            List<SavingGoalContribution> contributions =
                    savingGoalService.getContributionHistory(
                            goal.getId(),
                            email
                    );

            for (SavingGoalContribution contribution
                    : contributions) {

                LocalDate contributionDate =
                        contribution.getContributionDate();

                if (contributionDate == null
                        || contributionDate.isBefore(range.start)
                        || contributionDate.isAfter(range.end)) {
                    continue;
                }

                contributionsInPeriod =
                        contributionsInPeriod.add(
                                safeAmount(
                                        contribution.getAmount()
                                )
                        );

                contributionsCountInPeriod++;
            }
        }

        // -------------------------------------------------
        // 7. DEBT VÀ DEBT PAYMENT
        // -------------------------------------------------

        List<Debt> allDebts = debtService.getDebts(email);

        BigDecimal borrowedRemaining = ZERO;
        BigDecimal lentRemaining = ZERO;
        BigDecimal paidOnDebtsAllTime = ZERO;
        BigDecimal debtPaymentsInPeriod = ZERO;

        int activeDebtCount = 0;
        int debtPaymentsCountInPeriod = 0;

        for (Debt debt : allDebts) {

            // Tổng thanh toán lũy kế của từng khoản nợ.
            paidOnDebtsAllTime =
                    paidOnDebtsAllTime.add(
                            safeAmount(
                                    debtService.getPaidAmount(debt)
                            )
                    );

            // Lịch sử thanh toán theo ngày.
            List<DebtPayment> payments =
                    debtService.getPaymentHistory(
                            debt.getId(),
                            email
                    );

            for (DebtPayment payment : payments) {

                LocalDate paymentDate =
                        payment.getPaymentDate();

                if (paymentDate == null
                        || paymentDate.isBefore(range.start)
                        || paymentDate.isAfter(range.end)) {
                    continue;
                }

                debtPaymentsInPeriod =
                        debtPaymentsInPeriod.add(
                                safeAmount(payment.getAmount())
                        );

                debtPaymentsCountInPeriod++;
            }

            // Chỉ cộng công nợ đang hoạt động.
            if (!"ACTIVE".equals(debt.getStatus())) {
                continue;
            }

            activeDebtCount++;

            BigDecimal remaining =
                    safeAmount(
                            debtService.getRemainingAmount(debt)
                    );

            if ("BORROWED".equals(debt.getDirection())) {

                borrowedRemaining =
                        borrowedRemaining.add(remaining);

            } else if ("LENT".equals(debt.getDirection())) {

                lentRemaining =
                        lentRemaining.add(remaining);
            }
        }

        // -------------------------------------------------
        // 8. BUDGET VÀ CHI TIÊU THỰC TẾ
        // -------------------------------------------------

        List<Budget> allBudgets =
                budgetRepository
                        .findByUserOrderByCreatedAtDesc(user);

        List<BudgetStatistic> budgetStats =
                new ArrayList<>();

        int exceededBudgetCount = 0;

        for (Budget budget : allBudgets) {

            if (budget.getStartDate() == null
                    || budget.getEndDate() == null
                    || budget.getCategory() == null) {
                continue;
            }

            // Lấy phần giao giữa thời gian ngân sách
            // và khoảng thời gian người dùng chọn.
            LocalDate overlapStart =
                    budget.getStartDate().isAfter(range.start)
                    ? budget.getStartDate()
                    : range.start;

            LocalDate overlapEnd =
                    budget.getEndDate().isBefore(range.end)
                    ? budget.getEndDate()
                    : range.end;

            if (overlapEnd.isBefore(overlapStart)) {
                continue;
            }

            BigDecimal spent = ZERO;

            for (Transaction transaction : periodTransactions) {

                if (!"EXPENSE".equals(transaction.getType())) {
                    continue;
                }

                LocalDate transactionDate =
                        transaction.getTransactionDate();

                if (transactionDate == null
                        || transactionDate.isBefore(overlapStart)
                        || transactionDate.isAfter(overlapEnd)) {
                    continue;
                }

                if (transaction.getCategory() == null
                        || !transaction.getCategory()
                                .getId()
                                .equals(budget.getCategory().getId())) {
                    continue;
                }

                spent = spent.add(
                        safeAmount(transaction.getAmount())
                );
            }

            BigDecimal fullBudgetAmount =
                    safeAmount(budget.getAmount());

            /*
             * Nếu bộ lọc chỉ lấy một phần thời gian của ngân sách,
             * phân bổ hạn mức tương ứng theo số ngày giao nhau.
             * Nếu lấy toàn bộ thời gian ngân sách thì giữ nguyên hạn mức.
             */
            long budgetDays =
                    ChronoUnit.DAYS.between(
                            budget.getStartDate(),
                            budget.getEndDate()
                    ) + 1;

            long overlapDays =
                    ChronoUnit.DAYS.between(
                            overlapStart,
                            overlapEnd
                    ) + 1;

            BigDecimal budgetAmount = fullBudgetAmount;

            if (budgetDays > 0 && overlapDays < budgetDays) {
                budgetAmount = fullBudgetAmount
                        .multiply(BigDecimal.valueOf(overlapDays))
                        .divide(
                                BigDecimal.valueOf(budgetDays),
                                2,
                                RoundingMode.HALF_UP
                        );
            }

            BigDecimal remaining =
                    budgetAmount.subtract(spent);

            BigDecimal percentage = ZERO;

            if (budgetAmount.compareTo(ZERO) > 0) {
                percentage = spent
                        .multiply(HUNDRED)
                        .divide(
                                budgetAmount,
                                2,
                                RoundingMode.HALF_UP
                        );
            }

            if (remaining.compareTo(ZERO) < 0) {
                exceededBudgetCount++;
            }

            budgetStats.add(
                    new BudgetStatistic(
                            budget.getCategory().getName(),
                            budgetAmount,
                            spent,
                            remaining,
                            percentage,
                            overlapStart,
                            overlapEnd
                    )
            );
        }

        budgetStats.sort(
                Comparator.comparing(
                        BudgetStatistic::getPercentage,
                        Comparator.reverseOrder()
                )
        );

        // -------------------------------------------------
        // 9. GIAO DỊCH GẦN ĐÂY
        // TransactionService đã sắp xếp mới nhất trước.
        // -------------------------------------------------

        List<Transaction> recentTransactions =
                new ArrayList<>();

        for (Transaction transaction : periodTransactions) {

            if (recentTransactions.size() >= 10) {
                break;
            }

            recentTransactions.add(transaction);
        }

        // -------------------------------------------------
        // 10. TRẢ DỮ LIỆU CHO THYMELEAF
        // -------------------------------------------------

        Map<String, Object> result =
                new LinkedHashMap<>();

        result.put("period", range.period);
        result.put("periodLabel", range.label);
        result.put("startDate", range.start);
        result.put("endDate", range.end);

        result.put("totalIncome", totalIncome);
        result.put("totalExpense", totalExpense);
        result.put("netAmount", netAmount);
        result.put("savingRate", savingRate);

        result.put("incomeCount", incomeCount);
        result.put("expenseCount", expenseCount);
        result.put(
                "transactionCount",
                periodTransactions.size()
        );

        result.put(
                "averageDailyExpense",
                averageDailyExpense
        );

        result.put(
                "largestCategory",
                categoryStats.isEmpty()
                ? "Chưa có dữ liệu"
                : categoryStats.get(0).getName()
        );

        result.put("categoryStats", categoryStats);
        result.put("categoryChartLabels", categoryChartLabels);
        result.put("categoryChartValues", categoryChartValues);
        result.put("categoryChartColors", categoryChartColors);

        result.put("chartLabels", chartData.labels);
        result.put("chartIncome", chartData.income);
        result.put("chartExpense", chartData.expense);

        result.put("recentTransactions", recentTransactions);

        result.put("totalWalletBalance", totalWalletBalance);
        result.put("walletCount", wallets.size());

        result.put("activeGoalCount", activeGoalCount);
        result.put("completedGoalCount", completedGoalCount);
        result.put("heldGoalAmount", heldGoalAmount);

        result.put("contributionsInPeriod", contributionsInPeriod);
        result.put(
                "contributionsCountInPeriod",
                contributionsCountInPeriod
        );

        result.put("borrowedRemaining", borrowedRemaining);
        result.put("lentRemaining", lentRemaining);
        result.put("activeDebtCount", activeDebtCount);

        result.put("paidOnDebtsAllTime", paidOnDebtsAllTime);
        result.put("debtPaymentsInPeriod", debtPaymentsInPeriod);
        result.put(
                "debtPaymentsCountInPeriod",
                debtPaymentsCountInPeriod
        );

        result.put("budgetStats", budgetStats);
        result.put("budgetCount", budgetStats.size());
        result.put("exceededBudgetCount", exceededBudgetCount);

        result.put(
                "noTransactions",
                periodTransactions.isEmpty()
        );

        return result;
    }

    // =====================================================
    // TẠO DỮ LIỆU BIỂU ĐỒ THU CHI
    // =====================================================

    private ChartData buildChart(
            DateRange range,
            List<Transaction> transactions
    ) {
        ChartData result = new ChartData();

        long days = ChronoUnit.DAYS.between(
                range.start,
                range.end
        ) + 1;

        boolean daily = days <= 45;

        Map<String, Integer> indexByKey =
                new LinkedHashMap<>();

        if (daily) {

            LocalDate day = range.start;

            while (!day.isAfter(range.end)) {

                String key = day.toString();

                indexByKey.put(key, indexByKey.size());

                result.labels.add(
                        day.format(DAY_FORMAT)
                );

                result.income.add(ZERO);
                result.expense.add(ZERO);

                day = day.plusDays(1);
            }

        } else {

            YearMonth month = YearMonth.from(range.start);
            YearMonth lastMonth = YearMonth.from(range.end);

            while (!month.isAfter(lastMonth)) {

                String key = month.toString();

                indexByKey.put(key, indexByKey.size());

                result.labels.add(
                        month.format(MONTH_FORMAT)
                );

                result.income.add(ZERO);
                result.expense.add(ZERO);

                month = month.plusMonths(1);
            }
        }

        for (Transaction transaction : transactions) {

            LocalDate date = transaction.getTransactionDate();

            if (date == null) {
                continue;
            }

            String key = daily
                    ? date.toString()
                    : YearMonth.from(date).toString();

            Integer index = indexByKey.get(key);

            if (index == null) {
                continue;
            }

            BigDecimal amount =
                    safeAmount(transaction.getAmount());

            if ("INCOME".equals(transaction.getType())) {

                result.income.set(
                        index,
                        result.income.get(index).add(amount)
                );

            } else if ("EXPENSE".equals(transaction.getType())) {

                result.expense.set(
                        index,
                        result.expense.get(index).add(amount)
                );
            }
        }

        return result;
    }

    // =====================================================
    // XÁC ĐỊNH KHOẢNG THỜI GIAN
    // =====================================================

    private DateRange resolveRange(
            String requestedPeriod,
            LocalDate requestedStart,
            LocalDate requestedEnd
    ) {

        LocalDate today = LocalDate.now();

        String period = requestedPeriod == null
                ? "month"
                : requestedPeriod;

        LocalDate start;
        LocalDate end;
        String label;

        switch (period) {

            case "lastMonth":

                YearMonth lastMonth =
                        YearMonth.from(today).minusMonths(1);

                start = lastMonth.atDay(1);
                end = lastMonth.atEndOfMonth();
                label = "Tháng trước";
                break;

            case "quarter":

                start = YearMonth.from(today)
                        .minusMonths(2)
                        .atDay(1);

                end = today;
                label = "3 tháng gần đây";
                break;

            case "year":

                start = LocalDate.of(
                        today.getYear(),
                        1,
                        1
                );

                end = today;
                label = "Năm nay";
                break;

            case "custom":

                start = requestedStart != null
                        ? requestedStart
                        : today.withDayOfMonth(1);

                end = requestedEnd != null
                        ? requestedEnd
                        : today;

                if (end.isBefore(start)) {
                    LocalDate temp = start;
                    start = end;
                    end = temp;
                }

                label = "Khoảng thời gian tùy chọn";
                break;

            case "month":
            default:

                period = "month";
                start = today.withDayOfMonth(1);
                end = today;
                label = "Tháng này";
                break;
        }

        return new DateRange(
                period,
                label,
                start,
                end
        );
    }

    // =====================================================
    // HÀM HỖ TRỢ
    // =====================================================

    private BigDecimal safeAmount(BigDecimal amount) {
        return amount == null ? ZERO : amount;
    }

    private String defaultCategoryColor(int index) {

        String[] colors = {
            "#6c5ce7",
            "#17a673",
            "#f5a623",
            "#339af0",
            "#e05a65",
            "#a0a8b8",
            "#db70a9",
            "#12a4a6"
        };

        return colors[index % colors.length];
    }

    private static class DateRange {

        private final String period;
        private final String label;
        private final LocalDate start;
        private final LocalDate end;

        private DateRange(
                String period,
                String label,
                LocalDate start,
                LocalDate end
        ) {
            this.period = period;
            this.label = label;
            this.start = start;
            this.end = end;
        }
    }

    private static class ChartData {

        private final List<String> labels =
                new ArrayList<>();

        private final List<BigDecimal> income =
                new ArrayList<>();

        private final List<BigDecimal> expense =
                new ArrayList<>();
    }

    private static class CategoryAccumulator {

        private final String name;
        private final String color;

        private BigDecimal amount = ZERO;
        private int count;

        private CategoryAccumulator(
                String name,
                String color
        ) {
            this.name = name;
            this.color = color;
        }
    }

    // =====================================================
    // DTO THỐNG KÊ DANH MỤC
    // =====================================================

    public static class CategoryStatistic {

        private final String name;
        private final String color;
        private final BigDecimal amount;
        private final BigDecimal percentage;
        private final int transactionCount;

        public CategoryStatistic(
                String name,
                String color,
                BigDecimal amount,
                BigDecimal percentage,
                int transactionCount
        ) {
            this.name = name;
            this.color = color;
            this.amount = amount;
            this.percentage = percentage;
            this.transactionCount = transactionCount;
        }

        public String getName() {
            return name;
        }

        public String getColor() {
            return color;
        }

        public BigDecimal getAmount() {
            return amount;
        }

        public BigDecimal getPercentage() {
            return percentage;
        }

        public int getTransactionCount() {
            return transactionCount;
        }
    }

    // =====================================================
    // DTO THỐNG KÊ NGÂN SÁCH
    // =====================================================

    public static class BudgetStatistic {

        private final String categoryName;
        private final BigDecimal budgetAmount;
        private final BigDecimal spentAmount;
        private final BigDecimal remainingAmount;
        private final BigDecimal percentage;
        private final LocalDate startDate;
        private final LocalDate endDate;

        public BudgetStatistic(
                String categoryName,
                BigDecimal budgetAmount,
                BigDecimal spentAmount,
                BigDecimal remainingAmount,
                BigDecimal percentage,
                LocalDate startDate,
                LocalDate endDate
        ) {
            this.categoryName = categoryName;
            this.budgetAmount = budgetAmount;
            this.spentAmount = spentAmount;
            this.remainingAmount = remainingAmount;
            this.percentage = percentage;
            this.startDate = startDate;
            this.endDate = endDate;
        }

        public String getCategoryName() {
            return categoryName;
        }

        public BigDecimal getBudgetAmount() {
            return budgetAmount;
        }

        public BigDecimal getSpentAmount() {
            return spentAmount;
        }

        public BigDecimal getRemainingAmount() {
            return remainingAmount;
        }

        public BigDecimal getPercentage() {
            return percentage;
        }

        public LocalDate getStartDate() {
            return startDate;
        }

        public LocalDate getEndDate() {
            return endDate;
        }
    }
}