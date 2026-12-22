
package com.vn.financemanage.service;

import com.vn.financemanage.entity.SavingGoal;
import com.vn.financemanage.entity.SavingGoalContribution;
import com.vn.financemanage.entity.User;
import com.vn.financemanage.entity.Wallet;

import com.vn.financemanage.repository.SavingGoalRepository;
import com.vn.financemanage.repository.SavingGoalContributionRepository;
import com.vn.financemanage.repository.UserRepository;
import com.vn.financemanage.repository.WalletRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class SavingGoalService {

    private static final String SAVING = "SAVING";
    private static final String PURCHASE = "PURCHASE";

    private static final String DAILY = "DAILY";
    private static final String WEEKLY = "WEEKLY";
    private static final String MONTHLY = "MONTHLY";

    private static final String ACTIVE = "ACTIVE";
    private static final String COMPLETED = "COMPLETED";
    private static final String CANCELLED = "CANCELLED";

    private static final String HELD = "HELD";
    private static final String RETURNED = "RETURNED";

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal ONE_HUNDRED =
            BigDecimal.valueOf(100);

    private final SavingGoalRepository savingGoalRepository;
    private final SavingGoalContributionRepository contributionRepository;
    private final UserRepository userRepository;
    private final WalletRepository walletRepository;

    public SavingGoalService(
            SavingGoalRepository savingGoalRepository,
            SavingGoalContributionRepository contributionRepository,
            UserRepository userRepository,
            WalletRepository walletRepository
    ) {
        this.savingGoalRepository = savingGoalRepository;
        this.contributionRepository = contributionRepository;
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
    }

    // =========================================================
    // 1. LẤY TẤT CẢ MỤC TIÊU CỦA USER
    // =========================================================

    @Transactional(readOnly = true)
    public List<SavingGoal> getGoals(String email) {

        User user = getUserByEmail(email);

        return savingGoalRepository
                .findByUserOrderByCreatedAtDesc(user);
    }

    // =========================================================
    // 2. LẤY MỤC TIÊU THEO TRẠNG THÁI
    // ACTIVE / COMPLETED / CANCELLED
    // =========================================================

    @Transactional(readOnly = true)
    public List<SavingGoal> getGoalsByStatus(
            String email,
            String status
    ) {
        User user = getUserByEmail(email);

        validateStatus(status);

        return savingGoalRepository
                .findByUserAndStatusOrderByCreatedAtDesc(
                        user,
                        status
                );
    }

    // =========================================================
    // 3. LẤY MỘT MỤC TIÊU
    // PHẢI THUỘC USER HIỆN TẠI
    // =========================================================

    @Transactional(readOnly = true)
    public SavingGoal getGoal(
            Long goalId,
            String email
    ) {
        User user = getUserByEmail(email);

        if (goalId == null) {
            throw new IllegalArgumentException(
                    "Mã mục tiêu không hợp lệ"
            );
        }

        return savingGoalRepository
                .findByIdAndUser(goalId, user)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy mục tiêu tiết kiệm"
                        )
                );
    }

    // =========================================================
    // 4. LẤY DANH SÁCH VÍ CỦA USER
    // =========================================================

    @Transactional(readOnly = true)
    public List<Wallet> getWallets(String email) {

        User user = getUserByEmail(email);

        return walletRepository
                .findByUserOrderByCreatedAtDesc(user);
    }

    // =========================================================
    // 5. TÍNH SỐ TIỀN HIỆN CÓ TRONG HŨ
    //
    // currentAmount = SUM(contributions có status HELD)
    // Không lưu currentAmount trong saving_goals.
    // =========================================================

    @Transactional(readOnly = true)
    public BigDecimal getCurrentAmount(
            Long goalId,
            String email
    ) {
        SavingGoal goal = getGoal(goalId, email);

        return getCurrentAmount(goal);
    }

    private BigDecimal getCurrentAmount(SavingGoal goal) {

        BigDecimal amount =
                contributionRepository.sumHeldAmountByGoal(goal);

        return amount == null ? ZERO : amount;
    }

    // =========================================================
    // 6. TÍNH SỐ TIỀN CÒN THIẾU
    // =========================================================

    @Transactional(readOnly = true)
    public BigDecimal getRemainingAmount(
            Long goalId,
            String email
    ) {
        SavingGoal goal = getGoal(goalId, email);

        if (COMPLETED.equals(goal.getStatus())
                || CANCELLED.equals(goal.getStatus())) {
            return ZERO;
        }

        BigDecimal currentAmount = getCurrentAmount(goal);

        BigDecimal remaining =
                goal.getTargetAmount().subtract(currentAmount);

        return remaining.compareTo(ZERO) < 0
                ? ZERO
                : remaining;
    }

    // =========================================================
    // 7. TÍNH PHẦN TRĂM HOÀN THÀNH
    //
    // Mục tiêu COMPLETED được hiển thị là 100%.
    // =========================================================

    @Transactional(readOnly = true)
    public BigDecimal getProgressPercent(
            Long goalId,
            String email
    ) {
        SavingGoal goal = getGoal(goalId, email);

        return getProgressPercent(goal);
    }

    private BigDecimal getProgressPercent(SavingGoal goal) {

        if (COMPLETED.equals(goal.getStatus())) {
            return ONE_HUNDRED;
        }

        if (goal.getTargetAmount() == null
                || goal.getTargetAmount().compareTo(ZERO) <= 0) {
            return ZERO;
        }

        BigDecimal currentAmount = getCurrentAmount(goal);

        BigDecimal percentage = currentAmount
                .multiply(ONE_HUNDRED)
                .divide(
                        goal.getTargetAmount(),
                        2,
                        RoundingMode.HALF_UP
                );

        if (percentage.compareTo(ONE_HUNDRED) > 0) {
            return ONE_HUNDRED;
        }

        return percentage;
    }

    // =========================================================
    // 8. SỐ TIỀN HIỂN THỊ TRÊN THẺ MỤC TIÊU
    //
    // Khi COMPLETED, tiền đã được trả về ví nên HELD = 0.
    // Tuy vậy, thẻ mục tiêu vẫn hiển thị số tiền mục tiêu
    // và tiến độ 100% để giữ ý nghĩa lịch sử hoàn thành.
    // =========================================================

    @Transactional(readOnly = true)
    public BigDecimal getDisplayCurrentAmount(
            Long goalId,
            String email
    ) {
        SavingGoal goal = getGoal(goalId, email);

        if (COMPLETED.equals(goal.getStatus())) {
            return goal.getTargetAmount();
        }

        return getCurrentAmount(goal);
    }

    // =========================================================
    // 9. TẠO MỤC TIÊU
    // =========================================================

    @Transactional
    public void createGoal(
            String email,
            String name,
            String goalType,
            BigDecimal targetAmount,
            LocalDate startDate,
            LocalDate deadline,
            String frequency,
            String description
    ) {
        User user = getUserByEmail(email);

        validateGoalName(name);
        validateGoalType(goalType);
        validateAmount(targetAmount);
        validateFrequency(frequency);
        validateGoalDates(startDate, deadline);
        String cleanDescription = normalizeDescription(description);

        // Đếm các kỳ từ thời điểm bắt đầu kế hoạch
        // đến hạn hoàn thành.
        LocalDate planStart = startDate.isAfter(LocalDate.now())
                ? startDate
                : LocalDate.now();

        BigDecimal plannedAmount = calculatePlannedAmount(
                targetAmount,
                ZERO,
                planStart,
                deadline,
                frequency
        );

        SavingGoal goal = new SavingGoal();

        goal.setUser(user);
        goal.setName(name.trim());
        goal.setGoalType(goalType);
        goal.setTargetAmount(targetAmount.setScale(
                2, RoundingMode.HALF_UP));
        goal.setStartDate(startDate);
        goal.setDeadline(deadline);
        goal.setFrequency(frequency);
        goal.setPlannedAmount(plannedAmount);

        // Lưu lại kế hoạch ban đầu để so sánh về sau.
        goal.setOriginalDeadline(deadline);
        goal.setOriginalFrequency(frequency);
        goal.setOriginalPlannedAmount(plannedAmount);

        goal.setDescription(cleanDescription);
        goal.setStatus(ACTIVE);
        goal.setCompletedAt(null);

        savingGoalRepository.save(goal);
    }

    // =========================================================
        // 10. CẬP NHẬT TOÀN BỘ THÔNG TIN MỤC TIÊU
        //
        // - Cập nhật tên, loại và mô tả.
        // - Cập nhật số tiền mục tiêu.
        // - Cập nhật ngày bắt đầu và hạn hoàn thành.
        // - Cập nhật chu kỳ ngày / tuần / tháng.
        // - Tính lại plannedAmount.
        // - Lưu lịch sử thay đổi kế hoạch.
        // =========================================================

        @Transactional
        public void updateGoalDetails(
                Long goalId,
                String email,
                String name,
                String goalType,
                BigDecimal targetAmount,
                LocalDate startDate,
                LocalDate deadline,
                String frequency,
                String description
        ) {
        // Lấy mục tiêu và kiểm tra quyền sở hữu.
        SavingGoal goal = getGoal(goalId, email);

        // Chỉ cho phép sửa mục tiêu đang hoạt động.
        validateEditableGoal(goal);

        // Kiểm tra dữ liệu đầu vào.
        validateGoalName(name);
        validateGoalType(goalType);
        validateAmount(targetAmount);
        validateFrequency(frequency);
        validateGoalDates(startDate, deadline);

        String cleanDescription = normalizeDescription(description);

        BigDecimal normalizedTargetAmount =
                targetAmount.setScale(2, RoundingMode.HALF_UP);

        // Số tiền đang được giữ trong mục tiêu.
        BigDecimal currentAmount = getCurrentAmount(goal);

        /*
        * Không cho giảm mục tiêu xuống bằng hoặc thấp hơn
        * số tiền đang tích lũy, vì mục tiêu vẫn ở trạng thái ACTIVE.
        */
        if (normalizedTargetAmount.compareTo(currentAmount) <= 0) {
                throw new IllegalArgumentException(
                        "Số tiền mục tiêu mới phải lớn hơn số tiền "
                        + "đang tích lũy trong mục tiêu."
                );
        }

        /*
        * Xác định ngày bắt đầu tính kế hoạch.
        * Nếu ngày bắt đầu nằm trong quá khứ thì tính từ hôm nay.
        * Nếu ngày bắt đầu nằm trong tương lai thì tính từ ngày đó.
        */
        LocalDate today = LocalDate.now();

        LocalDate planStart = startDate.isAfter(today)
                ? startDate
                : today;

        // Tính lại số tiền dự kiến phải tiết kiệm mỗi kỳ.
        BigDecimal newPlannedAmount = calculatePlannedAmount(
                normalizedTargetAmount,
                currentAmount,
                planStart,
                deadline,
                frequency
        );


        // Cập nhật các trường thông tin cơ bản.
        goal.setName(name.trim());
        goal.setGoalType(goalType);
        goal.setDescription(cleanDescription);

        // Cập nhật các trường kế hoạch.
        goal.setTargetAmount(normalizedTargetAmount);
        goal.setStartDate(startDate);
        goal.setDeadline(deadline);
        goal.setFrequency(frequency);
        goal.setPlannedAmount(newPlannedAmount);

        // Lưu mục tiêu.
        savingGoalRepository.save(goal);
        }

    // =========================================================
    // 11. ĐIỀU CHỈNH KẾ HOẠCH
    //
    // - Không thay đổi số tiền mục tiêu.
    // - Hạn mới không được sớm hơn hạn cũ.
    // - Tính lại plannedAmount dựa trên số tiền còn thiếu.
    // - Ghi lại lịch sử trước khi cập nhật.
    // =========================================================

    @Transactional
    public void updatePlan(
            Long goalId,
            String email,
            LocalDate newDeadline,
            String newFrequency
    ) {
        SavingGoal goal = getGoal(goalId, email);

        validateEditableGoal(goal);
        validateFrequency(newFrequency);

        if (newDeadline == null) {
            throw new IllegalArgumentException(
                    "Hạn hoàn thành không được để trống"
            );
        }

        if (newDeadline.isBefore(goal.getDeadline())) {
            throw new IllegalArgumentException(
                    "Hạn mới không được sớm hơn hạn đã đặt. "
                    + "Bạn chỉ có thể giữ nguyên hoặc kéo dài hạn."
            );
        }

        if (newDeadline.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Hạn hoàn thành không được ở trong quá khứ"
            );
        }

        // Nếu không đổi kế hoạch thì không tạo bản ghi history.
        if (newDeadline.equals(goal.getDeadline())
                && newFrequency.equals(goal.getFrequency())) {
            return;
        }

        BigDecimal currentAmount = getCurrentAmount(goal);
        BigDecimal remaining = goal.getTargetAmount()
                .subtract(currentAmount);

        if (remaining.compareTo(ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Mục tiêu đã đạt số tiền yêu cầu"
            );
        }

        LocalDate planStart = LocalDate.now();

        if (planStart.isBefore(goal.getStartDate())) {
            planStart = goal.getStartDate();
        }

        BigDecimal newPlannedAmount = calculatePlannedAmount(
                goal.getTargetAmount(),
                currentAmount,
                planStart,
                newDeadline,
                newFrequency
        );


        goal.setDeadline(newDeadline);
        goal.setFrequency(newFrequency);
        goal.setPlannedAmount(newPlannedAmount);

        savingGoalRepository.save(goal);
    }

    // =========================================================
    // 12. GÓP TIỀN VÀO MỤC TIÊU
    //
    // - Trừ tiền ví.
    // - Ghi saving_goal_contributions.
    // - Không tạo Transaction.
    // - Không cho góp vượt quá số tiền còn thiếu.
    // - Khi đạt đủ 100%, tự động hoàn tiền và hoàn thành goal.
    // =========================================================

    @Transactional
    public void contribute(
            String email,
            Long goalId,
            Long walletId,
            BigDecimal amount,
            LocalDate contributionDate,
            String note
    ) {
        User user = getUserByEmail(email);
        SavingGoal goal = getGoal(goalId, email);

        validateActiveGoal(goal);
        validateAmount(amount);

        if (contributionDate == null) {
            throw new IllegalArgumentException(
                    "Ngày góp tiền không được để trống"
            );
        }

        if (contributionDate.isBefore(goal.getStartDate())) {
            throw new IllegalArgumentException(
                    "Ngày góp tiền không được trước ngày bắt đầu mục tiêu"
            );
        }

        if (contributionDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Ngày góp tiền không được ở trong tương lai"
            );
        }

        String cleanNote = normalizeNote(note);

        BigDecimal currentAmount = getCurrentAmount(goal);

        BigDecimal remaining = goal.getTargetAmount()
                .subtract(currentAmount);

        if (remaining.compareTo(ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Mục tiêu đã đủ tiền"
            );
        }

        if (amount.compareTo(remaining) > 0) {
            throw new IllegalArgumentException(
                    "Số tiền góp vượt quá số tiền mục tiêu còn thiếu"
            );
        }

        Wallet wallet = getUserWallet(walletId, user);

        validateWalletBalance(wallet, amount);

        // Trừ số dư ví.
        wallet.setBalance(wallet.getBalance().subtract(amount));

        // Tạo bản ghi lịch sử góp.
        SavingGoalContribution contribution =
                new SavingGoalContribution();

        contribution.setSavingGoal(goal);
        contribution.setWallet(wallet);
        contribution.setAmount(amount.setScale(
                2, RoundingMode.HALF_UP));
        contribution.setContributionDate(contributionDate);
        contribution.setNote(cleanNote);
        contribution.setStatus(HELD);
        contribution.setReturnedAt(null);

        walletRepository.save(wallet);
        contributionRepository.saveAndFlush(contribution);

        // Nếu khoản góp này đạt đủ mục tiêu thì tự động hoàn thành.
        BigDecimal currentAfter = currentAmount.add(amount);

        if (currentAfter.compareTo(goal.getTargetAmount()) >= 0) {
            completeGoalInternal(goal);
        }
    }

    // =========================================================
    // 13. LẤY LỊCH SỬ GÓP TIỀN
    // Bao gồm cả HELD và RETURNED.
    // =========================================================

    @Transactional(readOnly = true)
    public List<SavingGoalContribution> getContributionHistory(
            Long goalId,
            String email
    ) {
        SavingGoal goal = getGoal(goalId, email);

        return contributionRepository
                .findBySavingGoalOrderByContributionDateDescCreatedAtDesc(
                        goal
                );
    }

    // =========================================================
    // 14. HOÀN LẠI MỘT KHOẢN GÓP
    //
    // Dùng khi người dùng muốn rút riêng một khoản góp.
    // Không xóa bản ghi; chuyển HELD -> RETURNED.
    // =========================================================

    @Transactional
    public void returnContribution(
            Long goalId,
            Long contributionId,
            String email
    ) {
        SavingGoal goal = getGoal(goalId, email);

        validateActiveGoal(goal);

        if (contributionId == null) {
            throw new IllegalArgumentException(
                    "Mã khoản góp không hợp lệ"
            );
        }

        SavingGoalContribution contribution =
                contributionRepository.findById(contributionId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Không tìm thấy khoản góp tiền"
                                )
                        );

        // Kiểm tra khoản góp thuộc đúng mục tiêu.
        if (contribution.getSavingGoal() == null
                || !contribution.getSavingGoal()
                        .getId().equals(goal.getId())) {
            throw new IllegalArgumentException(
                    "Khoản góp không thuộc mục tiêu này"
            );
        }

        if (!HELD.equals(contribution.getStatus())) {
            throw new IllegalArgumentException(
                    "Khoản góp này đã được hoàn về ví trước đó"
            );
        }

        Wallet wallet = contribution.getWallet();

        wallet.setBalance(
                getWalletBalance(wallet).add(contribution.getAmount())
        );

        contribution.setStatus(RETURNED);
        contribution.setReturnedAt(LocalDateTime.now());

        walletRepository.save(wallet);
        contributionRepository.save(contribution);
    }

    // =========================================================
    // 16. HOÀN THÀNH MỤC TIÊU
    //
    // Chỉ hoàn thành khi số tiền HELD đạt mục tiêu.
    // Tiền được trả lại đúng các ví đã góp.
    // =========================================================

    @Transactional
    public void completeGoal(
            Long goalId,
            String email
    ) {
        SavingGoal goal = getGoal(goalId, email);

        validateActiveGoal(goal);

        BigDecimal currentAmount = getCurrentAmount(goal);

        if (currentAmount.compareTo(goal.getTargetAmount()) < 0) {
            throw new IllegalArgumentException(
                    "Chưa thể hoàn thành vì số tiền trong hũ chưa đạt mục tiêu"
            );
        }

        completeGoalInternal(goal);
    }

    private void completeGoalInternal(SavingGoal goal) {

        BigDecimal currentAmount = getCurrentAmount(goal);

        if (currentAmount.compareTo(goal.getTargetAmount()) < 0) {
            throw new IllegalArgumentException(
                    "Số tiền trong hũ chưa đạt mục tiêu"
            );
        }

        // Trả lại tiền đúng từng ví góp.
        returnAllHeldContributions(goal);

        goal.setStatus(COMPLETED);
        goal.setCompletedAt(LocalDateTime.now());

        savingGoalRepository.save(goal);
    }

    
    // =========================================================
    // XÓA VĨNH VIỄN MỤC TIÊU
    //
    // - Chỉ xóa mục tiêu thuộc user hiện tại.
    // - Hoàn tiền các khoản HELD về đúng ví nguồn.
    // - Xóa lịch sử contribution trước do FK RESTRICT.
    // - Sau đó xóa SavingGoal.
    // - Lịch sử kế hoạch được database CASCADE xóa.
    // =========================================================

        @Transactional
        public void deleteGoal(
                Long goalId,
                String email
        ) {
                SavingGoal goal = getGoal(goalId, email);

                // Lấy toàn bộ lịch sử góp tiền.
                List<SavingGoalContribution> contributions =
                        contributionRepository
                                .findBySavingGoalOrderByContributionDateDescCreatedAtDesc(
                                        goal
                                );

                // Chỉ hoàn lại tiền vẫn đang giữ trong hũ.
                // Các khoản RETURNED không được cộng lại lần nữa.
                for (SavingGoalContribution contribution : contributions) {

                if (HELD.equals(contribution.getStatus())) {

                        Wallet wallet = contribution.getWallet();

                        wallet.setBalance(
                                getWalletBalance(wallet)
                                        .add(contribution.getAmount())
                        );

                        walletRepository.save(wallet);
                }
                }

                // Bắt buộc xóa các bản ghi con trước vì FK
                // saving_goal_contributions dùng ON DELETE RESTRICT.
                contributionRepository.deleteAll(contributions);
                contributionRepository.flush();

                // Xóa mục tiêu vĩnh viễn.
                // saving_goal_plan_history sẽ được CASCADE xóa.
                savingGoalRepository.delete(goal);
                savingGoalRepository.flush();
        }


    // =========================================================
    // 18. HOÀN TẤT CÁC KHOẢN ĐANG HELD
    // Trả tiền về đúng wallet_id của từng contribution.
    // Giữ nguyên bản ghi lịch sử.
    // =========================================================

    private void returnAllHeldContributions(SavingGoal goal) {

        List<SavingGoalContribution> contributions =
                contributionRepository
                        .findBySavingGoalAndStatusOrderByContributionDateDesc(
                                goal,
                                HELD
                        );

        LocalDateTime returnedTime = LocalDateTime.now();

        for (SavingGoalContribution contribution : contributions) {

            Wallet wallet = contribution.getWallet();

            wallet.setBalance(
                    getWalletBalance(wallet)
                            .add(contribution.getAmount())
            );

            contribution.setStatus(RETURNED);
            contribution.setReturnedAt(returnedTime);

            walletRepository.save(wallet);
            contributionRepository.save(contribution);
        }
    }

    // =========================================================
    // 19. TÍNH SỐ TIỀN CẦN TIẾT KIỆM MỖI KỲ
    //
    // DAILY   : số ngày tính cả ngày đầu và ngày cuối.
    // WEEKLY  : số tuần cần thiết, làm tròn lên.
    // MONTHLY : số tháng lịch tính cả tháng đầu và tháng cuối.
    // =========================================================

    private BigDecimal calculatePlannedAmount(
            BigDecimal targetAmount,
            BigDecimal currentAmount,
            LocalDate planStart,
            LocalDate deadline,
            String frequency
    ) {
        BigDecimal remaining = targetAmount.subtract(currentAmount);

        if (remaining.compareTo(ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Số tiền còn thiếu phải lớn hơn 0"
            );
        }

        if (planStart == null || deadline == null
                || deadline.isBefore(planStart)) {
            throw new IllegalArgumentException(
                    "Khoảng thời gian lập kế hoạch không hợp lệ"
            );
        }

        long periods;

        switch (frequency) {
            case DAILY:
                periods = ChronoUnit.DAYS.between(
                        planStart, deadline
                ) + 1;
                break;

            case WEEKLY:
                long days = ChronoUnit.DAYS.between(
                        planStart, deadline
                ) + 1;

                periods = (long) Math.ceil(days / 7.0);
                break;

            case MONTHLY:
                periods = ChronoUnit.MONTHS.between(
                        YearMonth.from(planStart),
                        YearMonth.from(deadline)
                ) + 1;
                break;

            default:
                throw new IllegalArgumentException(
                        "Chu kỳ tiết kiệm không hợp lệ"
                );
        }

        if (periods <= 0) {
            throw new IllegalArgumentException(
                    "Không còn kỳ tiết kiệm nào trong khoảng thời gian này"
            );
        }

        BigDecimal planned = remaining.divide(
                BigDecimal.valueOf(periods),
                2,
                RoundingMode.HALF_UP
        );

        // planned_amount phải > 0 theo constraint của database.
        if (planned.compareTo(ZERO) <= 0) {
            planned = new BigDecimal("0.01");
        }

        return planned;
    }

    // =========================================================
    // 20. LẤY USER THEO EMAIL
    // =========================================================

    private User getUserByEmail(String email) {

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                    "Không xác định được tài khoản"
            );
        }

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy tài khoản"
                        )
                );
    }

    // =========================================================
    // 21. LẤY VÍ VÀ KIỂM TRA QUYỀN SỞ HỮU
    // =========================================================

    private Wallet getUserWallet(
            Long walletId,
            User user
    ) {
        if (walletId == null) {
            throw new IllegalArgumentException(
                    "Vui lòng chọn ví"
            );
        }

        return walletRepository.findByIdAndUser(walletId, user)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Ví không tồn tại hoặc không thuộc tài khoản"
                        )
                );
    }

    // =========================================================
    // 22. VALIDATE TÊN MỤC TIÊU
    // =========================================================

    private void validateGoalName(String name) {

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Tên mục tiêu không được để trống"
            );
        }

        if (name.trim().length() > 150) {
            throw new IllegalArgumentException(
                    "Tên mục tiêu không được vượt quá 150 ký tự"
            );
        }
    }

    // =========================================================
    // 23. VALIDATE LOẠI MỤC TIÊU
    // =========================================================

    private void validateGoalType(String goalType) {

        if (!SAVING.equals(goalType)
                && !PURCHASE.equals(goalType)) {
            throw new IllegalArgumentException(
                    "Loại mục tiêu không hợp lệ"
            );
        }
    }

    // =========================================================
    // 24. VALIDATE SỐ TIỀN
    // =========================================================

    private void validateAmount(BigDecimal amount) {

        if (amount == null || amount.compareTo(ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Số tiền phải lớn hơn 0"
            );
        }

        if (amount.scale() > 2
                && amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException(
                    "Số tiền chỉ được có tối đa 2 chữ số thập phân"
            );
        }
    }

    // =========================================================
    // 25. VALIDATE CHU KỲ
    // =========================================================

    private void validateFrequency(String frequency) {

        if (!DAILY.equals(frequency)
                && !WEEKLY.equals(frequency)
                && !MONTHLY.equals(frequency)) {
            throw new IllegalArgumentException(
                    "Chu kỳ phải là ngày, tuần hoặc tháng"
            );
        }
    }

    // =========================================================
    // 26. VALIDATE NGÀY MỤC TIÊU
    // =========================================================

    private void validateGoalDates(
            LocalDate startDate,
            LocalDate deadline
    ) {
        if (startDate == null) {
            throw new IllegalArgumentException(
                    "Ngày bắt đầu không được để trống"
            );
        }

        if (deadline == null) {
            throw new IllegalArgumentException(
                    "Hạn hoàn thành không được để trống"
            );
        }

        if (deadline.isBefore(startDate)) {
            throw new IllegalArgumentException(
                    "Hạn hoàn thành không được trước ngày bắt đầu"
            );
        }

        if (deadline.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Hạn hoàn thành không được ở trong quá khứ"
            );
        }
    }

    // =========================================================
    // 27. VALIDATE TRẠNG THÁI
    // =========================================================

    private void validateStatus(String status) {

        if (!ACTIVE.equals(status)
                && !COMPLETED.equals(status)
                && !CANCELLED.equals(status)) {
            throw new IllegalArgumentException(
                    "Trạng thái mục tiêu không hợp lệ"
            );
        }
    }

    // =========================================================
    // 28. CHỈ SỬA MỤC TIÊU ACTIVE
    // =========================================================

    private void validateEditableGoal(SavingGoal goal) {

        if (!ACTIVE.equals(goal.getStatus())) {
            throw new IllegalArgumentException(
                    "Chỉ có thể sửa mục tiêu đang hoạt động"
            );
        }
    }

    private void validateActiveGoal(SavingGoal goal) {

        if (!ACTIVE.equals(goal.getStatus())) {
            throw new IllegalArgumentException(
                    "Chỉ có thể thực hiện thao tác với mục tiêu đang hoạt động"
            );
        }
    }

    // =========================================================
    // 29. KIỂM TRA SỐ DƯ VÍ
    // =========================================================

    private void validateWalletBalance(
            Wallet wallet,
            BigDecimal amount
    ) {
        BigDecimal balance = getWalletBalance(wallet);

        if (balance.compareTo(amount) < 0) {
            throw new IllegalArgumentException(
                    "Số dư ví không đủ để góp tiền vào mục tiêu"
            );
        }
    }

    private BigDecimal getWalletBalance(Wallet wallet) {

        if (wallet.getBalance() == null) {
            return ZERO;
        }

        return wallet.getBalance();
    }

    // =========================================================
    // 30. CHUẨN HÓA MÔ TẢ
    // =========================================================

    private String normalizeDescription(String description) {

        if (description == null || description.isBlank()) {
            return null;
        }

        String value = description.trim();

        if (value.length() > 500) {
            throw new IllegalArgumentException(
                    "Mô tả không được vượt quá 500 ký tự"
            );
        }

        return value;
    }

    // =========================================================
    // 31. CHUẨN HÓA GHI CHÚ GÓP TIỀN
    // =========================================================

    private String normalizeNote(String note) {

        if (note == null || note.isBlank()) {
            return null;
        }

        String value = note.trim();

        if (value.length() > 255) {
            throw new IllegalArgumentException(
                    "Ghi chú không được vượt quá 255 ký tự"
            );
        }

        return value;
    }
}
