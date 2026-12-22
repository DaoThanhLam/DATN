package com.vn.financemanage.service;

import com.vn.financemanage.dto.BudgetCard;
import com.vn.financemanage.entity.Budget;
import com.vn.financemanage.entity.Category;
import com.vn.financemanage.entity.User;
import com.vn.financemanage.repository.BudgetRepository;
import com.vn.financemanage.repository.CategoryRepository;
import com.vn.financemanage.repository.TransactionRepository;
import com.vn.financemanage.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.vn.financemanage.entity.NotificationReferenceType;
import com.vn.financemanage.entity.NotificationType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Service
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final NotificationService notificationService;


    public BudgetService(
            BudgetRepository budgetRepository,
            UserRepository userRepository,
            CategoryRepository categoryRepository,
            TransactionRepository transactionRepository,
            NotificationService notificationService
    ) {
        this.budgetRepository = budgetRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.notificationService = notificationService;
    }


    // =========================================================
    // GET BUDGET CARDS
    // =========================================================

    public List<BudgetCard> getBudgetCards(
            String email
    ) {

        User user = getUserByEmail(email);

        List<Budget> budgets =
                budgetRepository.findByUserOrderByStartDateDescCreatedAtDesc(user);

        return budgets.stream()
                .map(budget -> createBudgetCard(budget, user))
                .toList();
    }


    // =========================================================
    // TẠO BUDGET CARD
    // =========================================================

    private BudgetCard createBudgetCard(
            Budget budget,
            User user
    ) {

        BigDecimal budgetAmount = budget.getAmount();


        // =====================================================
        // 1. TỔNG CHI TIÊU
        //
        // Chỉ tính:
        // EXPENSE + NORMAL
        // =====================================================

        BigDecimal expenseAmount =
                transactionRepository.sumExpenseByBudget(
                        user,
                        budget.getCategory().getId(),
                        budget.getStartDate(),
                        budget.getEndDate()
                );


        if (expenseAmount == null) {
            expenseAmount = BigDecimal.ZERO;
        }


        // =====================================================
        // 2. TỔNG TIỀN HOÀN
        //
        // Chỉ tính REFUND liên quan đến các khoản chi
        // thuộc budget này.
        // =====================================================

        BigDecimal refundAmount =
                transactionRepository.sumRefundByBudget(
                        user,
                        budget.getCategory().getId(),
                        budget.getStartDate(),
                        budget.getEndDate()
                );


        if (refundAmount == null) {
            refundAmount = BigDecimal.ZERO;
        }


        // =====================================================
        // 3. ĐÃ CHI THỰC TẾ
        //
        // spent = expense - refund
        // =====================================================

        BigDecimal spentAmount =
                expenseAmount.subtract(refundAmount);


        // Không cho hiển thị số âm
        if (spentAmount.compareTo(BigDecimal.ZERO) < 0) {
            spentAmount = BigDecimal.ZERO;
        }


        // =====================================================
        // 4. CÒN LẠI
        //
        // remaining = budget - spent
        //
        // Có thể âm nếu vượt ngân sách.
        // =====================================================

        BigDecimal remainingAmount =
                budgetAmount.subtract(spentAmount);


        // =====================================================
        // 5. PHẦN TRĂM SỬ DỤNG
        // =====================================================

        BigDecimal percentage = BigDecimal.ZERO;

        if (budgetAmount.compareTo(BigDecimal.ZERO) > 0) {

            percentage =
                    spentAmount
                            .multiply(BigDecimal.valueOf(100))
                            .divide(
                                    budgetAmount,
                                    2,
                                    RoundingMode.HALF_UP
                            );
        }


        // =====================================================
        // 6. MỨC ĐỘ
        // =====================================================

        String level =
                calculateLevel(percentage);


        // =====================================================
        // 7. TẠO DTO
        // =====================================================

        return new BudgetCard(
                budget.getId(),
                budget.getCategory(),
                budgetAmount,
                spentAmount,
                remainingAmount,
                percentage,
                budget.getStartDate(),
                budget.getEndDate(),
                level
        );
    }


    // =========================================================
    // TÍNH LEVEL
    // =========================================================

    private String calculateLevel(
            BigDecimal percentage
    ) {

        // > 100%
        if (percentage.compareTo(
                BigDecimal.valueOf(100)
        ) > 0) {

            return "OVER";
        }


        // 90% -> 100%
        if (percentage.compareTo(
                BigDecimal.valueOf(90)
        ) >= 0) {

            return "DANGER";
        }


        // 70% -> < 90%
        if (percentage.compareTo(
                BigDecimal.valueOf(70)
        ) >= 0) {

            return "WARNING";
        }


        // < 70%
        return "SAFE";
    }


    // =========================================================
    // GET ONE BUDGET
    // =========================================================

    public Budget getBudget(
            Long id,
            String email
    ) {

        User user = getUserByEmail(email);

        return budgetRepository
                .findByIdAndUser(id, user)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy ngân sách"
                        )
                );
    }


    // =========================================================
    // ACTIVE EXPENSE CATEGORY
    // =========================================================

    public List<Category> getActiveExpenseCategories() {

        return categoryRepository
                .findByTypeAndStatusOrderByNameAsc(
                        "EXPENSE",
                        "ACTIVE"
                );
    }


    // =========================================================
    // CREATE
    // =========================================================

    @Transactional
    public void createBudget(
            String email,
            Long categoryId,
            BigDecimal amount,
            LocalDate startDate,
            LocalDate endDate
    ) {

        User user = getUserByEmail(email);


        // =====================================================
        // VALIDATE INPUT
        // =====================================================

        validateBudget(
                categoryId,
                amount,
                startDate,
                endDate
        );


        // =====================================================
        // LẤY CATEGORY
        // =====================================================

        Category category =
                categoryRepository
                        .findById(categoryId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Không tìm thấy danh mục"
                                )
                        );


        // =====================================================
        // CATEGORY PHẢI ACTIVE + EXPENSE
        // =====================================================

        validateCategory(category);


        // =====================================================
        // KHÔNG ĐƯỢC CHỒNG BUDGET
        // =====================================================

        validateNoOverlap(
                user,
                category,
                startDate,
                endDate,
                null
        );


        // =====================================================
        // TẠO BUDGET
        // =====================================================

        Budget budget = new Budget();

        budget.setUser(user);
        budget.setCategory(category);
        budget.setAmount(amount);
        budget.setStartDate(startDate);
        budget.setEndDate(endDate);


        budgetRepository.save(budget);
    }


    // =========================================================
    // UPDATE
    // =========================================================

    @Transactional
    public void updateBudget(
            Long id,
            String email,
            Long categoryId,
            BigDecimal amount,
            LocalDate startDate,
            LocalDate endDate
    ) {

        User user = getUserByEmail(email);


        // =====================================================
        // VALIDATE INPUT
        // =====================================================

        validateBudget(
                categoryId,
                amount,
                startDate,
                endDate
        );


        // =====================================================
        // LẤY BUDGET
        // =====================================================

        Budget budget =
                budgetRepository
                        .findByIdAndUser(id, user)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Không tìm thấy ngân sách"
                                )
                        );


        // =====================================================
        // LẤY CATEGORY
        // =====================================================

        Category category =
                categoryRepository
                        .findById(categoryId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Không tìm thấy danh mục"
                                )
                        );


        // =====================================================
        // VALIDATE CATEGORY
        // =====================================================

        validateCategory(category);


        // =====================================================
        // KIỂM TRA OVERLAP
        //
        // Phải bỏ qua chính budget đang sửa.
        // =====================================================

        validateNoOverlap(
                user,
                category,
                startDate,
                endDate,
                id
        );


        // =====================================================
        // UPDATE
        // =====================================================

        budget.setCategory(category);
        budget.setAmount(amount);
        budget.setStartDate(startDate);
        budget.setEndDate(endDate);


        budgetRepository.save(budget);
    }


    // =========================================================
    // DELETE
    // =========================================================

    @Transactional
    public void deleteBudget(
            Long id,
            String email
    ) {

        User user = getUserByEmail(email);


        Budget budget =
                budgetRepository
                        .findByIdAndUser(id, user)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Không tìm thấy ngân sách"
                                )
                        );


        budgetRepository.delete(budget);
    }


    // =========================================================
    // GET USER
    // =========================================================

    private User getUserByEmail(
            String email
    ) {

        return userRepository
                .findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy tài khoản"
                        )
                );
    }


    // =========================================================
    // VALIDATE BUDGET
    // =========================================================

    private void validateBudget(
            Long categoryId,
            BigDecimal amount,
            LocalDate startDate,
            LocalDate endDate
    ) {

        // CATEGORY
        if (categoryId == null) {

            throw new IllegalArgumentException(
                    "Vui lòng chọn danh mục chi tiêu"
            );
        }


        // AMOUNT
        if (amount == null
                || amount.compareTo(BigDecimal.ZERO) <= 0) {

            throw new IllegalArgumentException(
                    "Hạn mức chi tiêu phải lớn hơn 0"
            );
        }


        // START DATE
        if (startDate == null) {

            throw new IllegalArgumentException(
                    "Ngày bắt đầu không được để trống"
            );
        }


        // END DATE
        if (endDate == null) {

            throw new IllegalArgumentException(
                    "Ngày kết thúc không được để trống"
            );
        }


        // DATE RANGE
        if (endDate.isBefore(startDate)) {

            throw new IllegalArgumentException(
                    "Ngày kết thúc không được trước ngày bắt đầu"
            );
        }
    }


    // =========================================================
    // VALIDATE CATEGORY
    // =========================================================

    private void validateCategory(
            Category category
    ) {

        // Phải ACTIVE
        if (!"ACTIVE".equals(category.getStatus())) {

            throw new IllegalArgumentException(
                    "Danh mục này đã bị vô hiệu hóa"
            );
        }


        // Phải là EXPENSE
        if (!"EXPENSE".equals(category.getType())) {

            throw new IllegalArgumentException(
                    "Ngân sách chỉ áp dụng cho danh mục chi tiêu"
            );
        }
    }


    // =========================================================
    // VALIDATE OVERLAPPING BUDGET
    // =========================================================

    private void validateNoOverlap(
            User user,
            Category category,
            LocalDate startDate,
            LocalDate endDate,
            Long budgetId
    ) {

        boolean exists =
                budgetRepository.existsOverlappingBudget(
                        user,
                        category,
                        startDate,
                        endDate,
                        budgetId
                );


        if (exists) {

            throw new IllegalArgumentException(
                    "Ngân sách của danh mục này đã tồn tại trong khoảng thời gian bị trùng"
            );
        }
    }
    // =========================================================
        // LẤY GIAO DỊCH THEO NGÂN SÁCH
        // =========================================================

        public List<com.vn.financemanage.entity.Transaction>
        getTransactionsByBudget(Long budgetId, String email) {

        User user = getUserByEmail(email);

        // Chỉ lấy ngân sách thuộc về user đang đăng nhập
        Budget budget = budgetRepository
                .findByIdAndUser(budgetId, user)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy ngân sách"
                        )
                );

        Long categoryId = budget.getCategory().getId();

        // Giao dịch chi tiêu
        List<com.vn.financemanage.entity.Transaction> expenses =
                transactionRepository.findExpensesByBudget(
                        user,
                        categoryId,
                        budget.getStartDate(),
                        budget.getEndDate()
                );

        // Giao dịch hoàn tiền liên quan đến các khoản chi trên
        List<com.vn.financemanage.entity.Transaction> refunds =
                transactionRepository.findRefundsByBudget(
                        user,
                        categoryId,
                        budget.getStartDate(),
                        budget.getEndDate()
                );

        // Gộp hai danh sách
        List<com.vn.financemanage.entity.Transaction> transactions =
                new java.util.ArrayList<>();

        transactions.addAll(expenses);
        transactions.addAll(refunds);

        // Sắp xếp theo ngày giao dịch mới nhất
        transactions.sort(
                java.util.Comparator
                        .comparing(
                                com.vn.financemanage.entity.Transaction::getTransactionDate
                        )
                        .reversed()
                        .thenComparing(
                                com.vn.financemanage.entity.Transaction::getCreatedAt,
                                java.util.Comparator.reverseOrder()
                        )
        );

        return transactions;
        }
        // =========================================================
        // KIỂM TRA THÔNG BÁO NGÂN SÁCH
        // =========================================================

        @Transactional
        public void checkBudgetNotifications(
                String email,
                LocalDate transactionDate
        ) {
        User user = getUserByEmail(email);

        List<Budget> budgets =
                budgetRepository
                        .findByUserAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                                user,
                                transactionDate,
                                transactionDate
                        );

        for (Budget budget : budgets) {
                checkOneBudgetNotification(user, budget);
        }
        }


        // =========================================================
        // KIỂM TRA MỘT NGÂN SÁCH
        // =========================================================

        private void checkOneBudgetNotification(
                User user,
                Budget budget
        ) {
        BigDecimal expenseAmount =
                transactionRepository.sumExpenseByBudget(
                        user,
                        budget.getCategory().getId(),
                        budget.getStartDate(),
                        budget.getEndDate()
                );

        BigDecimal refundAmount =
                transactionRepository.sumRefundByBudget(
                        user,
                        budget.getCategory().getId(),
                        budget.getStartDate(),
                        budget.getEndDate()
                );

        if (expenseAmount == null) {
                expenseAmount = BigDecimal.ZERO;
        }

        if (refundAmount == null) {
                refundAmount = BigDecimal.ZERO;
        }

        // Chi tiêu thực tế = chi tiêu - hoàn tiền
        BigDecimal spentAmount =
                expenseAmount.subtract(refundAmount);

        if (spentAmount.compareTo(BigDecimal.ZERO) < 0) {
                spentAmount = BigDecimal.ZERO;
        }

        BigDecimal budgetAmount = budget.getAmount();

        if (budgetAmount == null
                || budgetAmount.compareTo(BigDecimal.ZERO) <= 0) {
                return;
        }

        BigDecimal percentage =
                spentAmount
                        .multiply(BigDecimal.valueOf(100))
                        .divide(
                                budgetAmount,
                                2,
                                RoundingMode.HALF_UP
                        );

        String categoryName = budget.getCategory().getName();

        // ĐẠT HOẶC VƯỢT 100%
        if (percentage.compareTo(BigDecimal.valueOf(100)) >= 0) {

                notificationService.createNotification(
                        user.getId(),
                        "Ngân sách đã vượt giới hạn",
                        "Ngân sách danh mục " + categoryName
                                + " đã sử dụng " + percentage
                                + "% hạn mức.",
                        NotificationType.BUDGET_EXCEEDED,
                        budget.getId(),
                        NotificationReferenceType.BUDGET
                );

        }
        // ĐẠT TỪ 75% ĐẾN DƯỚI 100%
        else if (percentage.compareTo(BigDecimal.valueOf(75)) >= 0) {

                notificationService.createNotification(
                        user.getId(),
                        "Cảnh báo ngân sách",
                        "Bạn đã sử dụng " + percentage
                                + "% ngân sách của danh mục "
                                + categoryName + ". Hãy chú ý chi tiêu.",
                        NotificationType.BUDGET_WARNING,
                        budget.getId(),
                        NotificationReferenceType.BUDGET
                );
        }
        }
}