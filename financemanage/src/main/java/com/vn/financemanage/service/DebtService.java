package com.vn.financemanage.service;

import com.vn.financemanage.entity.Debt;
import com.vn.financemanage.entity.DebtPayment;
import com.vn.financemanage.entity.User;
import com.vn.financemanage.entity.Wallet;
import com.vn.financemanage.repository.DebtPaymentRepository;
import com.vn.financemanage.repository.DebtRepository;
import com.vn.financemanage.repository.UserRepository;
import com.vn.financemanage.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.vn.financemanage.entity.NotificationReferenceType;
import com.vn.financemanage.entity.NotificationType;


import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class DebtService {

    private static final String BORROWED = "BORROWED";
    private static final String LENT = "LENT";

    private static final String ACTIVE = "ACTIVE";
    private static final String PAID = "PAID";
    private static final String CANCELLED = "CANCELLED";


    private final DebtRepository debtRepository;
    private final DebtPaymentRepository debtPaymentRepository;
    private final UserRepository userRepository;
    private final WalletRepository walletRepository;

    private final NotificationService notificationService;

    public DebtService(
            DebtRepository debtRepository,
            DebtPaymentRepository debtPaymentRepository,
            UserRepository userRepository,
            WalletRepository walletRepository,
            NotificationService notificationService
    ) {
        this.debtRepository = debtRepository;
        this.debtPaymentRepository = debtPaymentRepository;
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.notificationService = notificationService;
    }


    // =========================================================
    // 1. LẤY TẤT CẢ KHOẢN NỢ CỦA USER
    // =========================================================

    public List<Debt> getDebts(String email) {
        checkDebtNotifications(email);

        User user = getUserByEmail(email);

        return debtRepository
                .findByUserOrderByCreatedAtDesc(user);
    }


    // =========================================================
    // 2. LẤY KHOẢN NỢ ĐANG CÒN
    // =========================================================

    public List<Debt> getActiveDebts(String email) {

        User user = getUserByEmail(email);

        return debtRepository
                .findByUserAndStatusOrderByCreatedAtDesc(
                        user,
                        ACTIVE
                );
    }


    // =========================================================
    // 3. LẤY KHOẢN NỢ ĐÃ HOÀN TẤT
    // =========================================================

    public List<Debt> getPaidDebts(String email) {

        User user = getUserByEmail(email);

        return debtRepository
                .findByUserAndStatusOrderByCreatedAtDesc(
                        user,
                        PAID
                );
    }


    // =========================================================
    // 4. LẤY KHOẢN NỢ ĐÃ HỦY
    // =========================================================

    public List<Debt> getCancelledDebts(String email) {

        User user = getUserByEmail(email);

        return debtRepository
                .findByUserAndStatusOrderByCreatedAtDesc(
                        user,
                        CANCELLED
                );
    }


    // =========================================================
    // 5. LẤY 1 KHOẢN NỢ
    // PHẢI THUỘC USER
    // =========================================================

    public Debt getDebt(
            Long debtId,
            String email
    ) {

        User user = getUserByEmail(email);

        return debtRepository
                .findByIdAndUser(
                        debtId,
                        user
                )
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy khoản nợ"
                        )
                );
    }


    // =========================================================
    // 6. TÍNH TỔNG ĐÃ THANH TOÁN
    // =========================================================

    public BigDecimal getPaidAmount(
            Debt debt
    ) {

        BigDecimal paid =
                debtPaymentRepository.sumAmountByDebt(debt);

        if (paid == null) {
            return BigDecimal.ZERO;
        }

        return paid;
    }


    // =========================================================
    // 7. TÍNH SỐ TIỀN CÒN LẠI
    //
    // remaining =
    // originalAmount - paidAmount
    // =========================================================

    public BigDecimal getRemainingAmount(
            Debt debt
    ) {

        BigDecimal paidAmount =
                getPaidAmount(debt);

        BigDecimal remaining =
                debt.getOriginalAmount()
                        .subtract(paidAmount);

        if (remaining.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO;
        }

        return remaining;
    }

    public BigDecimal getProgressPercent(Debt debt) {

        if (debt == null || debt.getOriginalAmount() == null) {
                return BigDecimal.ZERO;
        }

        BigDecimal originalAmount = debt.getOriginalAmount();

        if (originalAmount.compareTo(BigDecimal.ZERO) <= 0) {
                return BigDecimal.ZERO;
        }

        BigDecimal paidAmount = getPaidAmount(debt);

        return paidAmount
                .multiply(BigDecimal.valueOf(100L))
                .divide(
                        originalAmount,
                        2,
                        java.math.RoundingMode.HALF_UP
                );
        }


    // =========================================================
    // 8. KIỂM TRA ĐÃ THANH TOÁN ĐỦ
    // =========================================================

    public boolean isPaid(
            Debt debt
    ) {

        return getRemainingAmount(debt)
                .compareTo(BigDecimal.ZERO) == 0;
    }


    // =========================================================
    // 9. KIỂM TRA QUÁ HẠN
    //
    // Chỉ quá hạn khi:
    //
    // deadline < hôm nay
    // AND còn nợ > 0
    // =========================================================

    public boolean isOverdue(
            Debt debt
    ) {

        if (debt.getDeadline() == null) {
            return false;
        }

        if (!ACTIVE.equals(debt.getStatus())) {
            return false;
        }

        BigDecimal remaining =
                getRemainingAmount(debt);

        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }

        return debt.getDeadline()
                .isBefore(LocalDate.now());
    }


    // =========================================================
    // 10. TẠO KHOẢN NỢ
    // =========================================================
    //
    // BORROWED:
    //   Mình vay người khác
    //   Wallet + originalAmount
    //
    // LENT:
    //   Mình cho người khác vay
    //   Wallet - originalAmount
    //
    // Không tạo Transaction.
    // =========================================================

    @Transactional
    public void createDebt(
            String email,
            String direction,
            String personName,
            BigDecimal originalAmount,
            Long walletId,
            LocalDate startDate,
            LocalDate deadline,
            String description
    ) {

        User user =
                getUserByEmail(email);


        // =====================================================
        // VALIDATE INPUT
        // =====================================================

        validateDirection(direction);

        validatePersonName(personName);

        validateAmount(originalAmount);

        validateStartDate(startDate);

        validateDeadline(
                startDate,
                deadline
        );


        // =====================================================
        // LẤY WALLET
        // =====================================================

        Wallet wallet =
                getUserWallet(
                        walletId,
                        user
                );


        // =====================================================
        // LENT:
        // MÌNH CHO NGƯỜI KHÁC VAY
        //
        // Phải đủ tiền trong ví.
        // =====================================================

        if (LENT.equals(direction)) {

            validateWalletBalance(
                    wallet,
                    originalAmount
            );
        }


        // =====================================================
        // TẠO DEBT
        // =====================================================

        Debt debt = new Debt();

        debt.setUser(user);
        debt.setDirection(direction);
        debt.setPersonName(personName.trim());
        debt.setOriginalAmount(originalAmount);
        debt.setWallet(wallet);
        debt.setStartDate(startDate);
        debt.setDeadline(deadline);
        debt.setDescription(
                normalizeDescription(description)
        );
        debt.setStatus(ACTIVE);


        debtRepository.save(debt);


        // =====================================================
        // CẬP NHẬT WALLET
        // =====================================================

        if (BORROWED.equals(direction)) {

            // Mình nhận tiền vay
            addWalletBalance(
                    wallet,
                    originalAmount
            );

        } else {

            // Mình đưa tiền cho người khác vay
            subtractWalletBalance(
                    wallet,
                    originalAmount
            );
        }


        walletRepository.save(wallet);
        // =====================================================
        // TẠO THÔNG BÁO BIẾN ĐỘNG SỐ DƯ KHI TẠO KHOẢN NỢ
        // =====================================================

        String title;
        String content;
        NotificationType notificationType;

        String formattedAmount = String.format(
                "%,.0f",
                originalAmount
        );

        String formattedBalance = String.format(
                "%,.0f",
                wallet.getBalance()
        );

        if (BORROWED.equals(direction)) {

        // Mình vay người khác
        // Ví được cộng tiền

        title = "Số dư ví tăng";

        content = "Bạn đã ghi nhận khoản vay "
                + formattedAmount + "đ từ "
                + personName.trim()
                + ". Ví \"" + wallet.getName()
                + "\" được cộng tiền. Số dư hiện tại: "
                + formattedBalance + "đ.";

        notificationType = NotificationType.TRANSACTION_INCOME;

        } else {

        // Mình cho người khác vay
        // Ví bị trừ tiền

        title = "Số dư ví giảm";

        content = "Bạn đã cho "
                + personName.trim()
                + " vay " + formattedAmount + "đ."
                + " Ví \"" + wallet.getName()
                + "\" đã trừ tiền. Số dư hiện tại: "
                + formattedBalance + "đ.";

        notificationType = NotificationType.TRANSACTION_EXPENSE;
        }

        notificationService.createNotification(
                user.getId(),
                title,
                content,
                notificationType,
                debt.getId(),
                NotificationReferenceType.DEBT
        );
    }


    // =========================================================
    // 11. SỬA KHOẢN NỢ
    // =========================================================
    //
    // Có thể sửa:
    //   personName
    //   originalAmount
    //   wallet
    //   startDate
    //   deadline
    //   description
    //
    // Nhưng nếu đã có payment:
    //   - không đổi direction
    //   - không đổi wallet
    //
    // originalAmount mới không được nhỏ hơn số đã trả.
    // =========================================================

    @Transactional
    public void updateDebt(
            Long debtId,
            String email,
            String direction,
            String personName,
            BigDecimal originalAmount,
            Long walletId,
            LocalDate startDate,
            LocalDate deadline,
            String description
    ) {

        User user =
                getUserByEmail(email);


        Debt debt =
                getDebt(
                        debtId,
                        email
                );


        if (CANCELLED.equals(debt.getStatus())) {

            throw new IllegalArgumentException(
                    "Không thể sửa khoản nợ đã hủy"
            );
        }


        if (PAID.equals(debt.getStatus())) {

            throw new IllegalArgumentException(
                    "Không thể sửa khoản nợ đã hoàn tất"
            );
        }


        // =====================================================
        // VALIDATE INPUT
        // =====================================================

        validateDirection(direction);

        validatePersonName(personName);

        validateAmount(originalAmount);

        validateStartDate(startDate);

        validateDeadline(
                startDate,
                deadline
        );


        // =====================================================
        // TÍNH SỐ ĐÃ TRẢ
        // =====================================================

        BigDecimal paidAmount =
                getPaidAmount(debt);


        // =====================================================
        // KHÔNG ĐƯỢC GIẢM NỢ GỐC
        // XUỐNG THẤP HƠN SỐ ĐÃ TRẢ
        // =====================================================

        if (originalAmount.compareTo(paidAmount) < 0) {

            throw new IllegalArgumentException(
                    "Số tiền nợ mới không được nhỏ hơn số tiền đã thanh toán"
            );
        }


        long paymentCount =
                debtPaymentRepository.countByDebt(debt);


        // =====================================================
        // NẾU ĐÃ CÓ PAYMENT
        //
        // Không đổi:
        //   direction
        //   wallet
        // =====================================================

        if (paymentCount > 0) {

            if (!debt.getDirection()
                    .equals(direction)) {

                throw new IllegalArgumentException(
                        "Không thể thay đổi loại khoản nợ sau khi đã có thanh toán"
                );
            }


            if (!debt.getWallet().getId()
                    .equals(walletId)) {

                throw new IllegalArgumentException(
                        "Không thể thay đổi ví của khoản nợ sau khi đã có thanh toán"
                );
            }
        }


        // =====================================================
        // LẤY WALLET MỚI
        // =====================================================

        Wallet newWallet =
                getUserWallet(
                        walletId,
                        user
                );


        Wallet oldWallet =
                debt.getWallet();


        BigDecimal oldAmount =
                debt.getOriginalAmount();


        String oldDirection =
                debt.getDirection();


        // =====================================================
        // TRƯỜNG HỢP CHƯA CÓ PAYMENT
        //
        // Có thể thay đổi:
        //   direction
        //   wallet
        //   amount
        //
        // Phải hoàn tác dòng tiền cũ
        // rồi áp dụng dòng tiền mới.
        // =====================================================

        if (paymentCount == 0) {

            // Hoàn tác khoản nợ cũ

            reverseInitialDebtEffect(
                    oldDirection,
                    oldWallet,
                    oldAmount
            );


            // Kiểm tra số dư cho khoản mới

            if (LENT.equals(direction)) {

                validateWalletBalance(
                        newWallet,
                        originalAmount
                );
            }


            // Áp dụng khoản nợ mới

            applyInitialDebtEffect(
                    direction,
                    newWallet,
                    originalAmount
            );


            if (!oldWallet.getId()
                    .equals(newWallet.getId())) {

                walletRepository.save(oldWallet);
                walletRepository.save(newWallet);

            } else {

                walletRepository.save(newWallet);
            }


        } else {

            // =================================================
            // ĐÃ CÓ PAYMENT
            //
            // Chỉ thay đổi amount bằng cách điều chỉnh phần
            // chênh lệch trên ví ban đầu.
            // =================================================

            BigDecimal difference =
                    originalAmount.subtract(oldAmount);


            if (difference.compareTo(BigDecimal.ZERO) > 0) {

                // Tăng nợ gốc

                if (BORROWED.equals(oldDirection)) {

                    addWalletBalance(
                            oldWallet,
                            difference
                    );

                } else {

                    validateWalletBalance(
                            oldWallet,
                            difference
                    );

                    subtractWalletBalance(
                            oldWallet,
                            difference
                    );
                }

            } else if (difference.compareTo(BigDecimal.ZERO) < 0) {

                BigDecimal absoluteDifference =
                        difference.abs();


                if (BORROWED.equals(oldDirection)) {

                    validateWalletBalance(
                            oldWallet,
                            absoluteDifference
                    );

                    subtractWalletBalance(
                            oldWallet,
                            absoluteDifference
                    );

                } else {

                    addWalletBalance(
                            oldWallet,
                            absoluteDifference
                    );
                }
            }


            walletRepository.save(oldWallet);
        }


        // =====================================================
        // UPDATE DEBT
        // =====================================================

        debt.setPersonName(
                personName.trim()
        );

        debt.setOriginalAmount(
                originalAmount
        );

        debt.setStartDate(
                startDate
        );

        debt.setDeadline(
                deadline
        );

        debt.setDescription(
                normalizeDescription(description)
        );


        // Chỉ cho đổi khi chưa payment
        if (paymentCount == 0) {

            debt.setDirection(direction);
            debt.setWallet(newWallet);
        }


        debtRepository.save(debt);
    }


    // =========================================================
    // 12. THÊM LẦN THANH TOÁN
    // =========================================================
    //
    // BORROWED:
    //   mình trả nợ
    //   Wallet -
    //
    // LENT:
    //   người khác trả nợ
    //   Wallet +
    //
    // Không cho payment > remaining.
    // =========================================================

    @Transactional
    public void createPayment(
            String email,
            Long debtId,
            Long walletId,
            BigDecimal amount,
            LocalDate paymentDate,
            String note
    ) {

        User user =
                getUserByEmail(email);


        Debt debt =
                getDebt(
                        debtId,
                        email
                );


        // =====================================================
        // KHÔNG THANH TOÁN KHOẢN ĐÃ HỦY
        // =====================================================

        if (CANCELLED.equals(debt.getStatus())) {

            throw new IllegalArgumentException(
                    "Không thể thanh toán khoản nợ đã hủy"
            );
        }


        // =====================================================
        // KHÔNG THANH TOÁN KHOẢN ĐÃ PAID
        // =====================================================

        if (PAID.equals(debt.getStatus())) {

            throw new IllegalArgumentException(
                    "Khoản nợ này đã được thanh toán đầy đủ"
            );
        }


        // =====================================================
        // VALIDATE AMOUNT
        // =====================================================

        validateAmount(amount);


        // =====================================================
        // PAYMENT DATE
        // =====================================================

        if (paymentDate == null) {

            throw new IllegalArgumentException(
                    "Ngày thanh toán không được để trống"
            );
        }


        if (paymentDate.isBefore(
                debt.getStartDate()
        )) {

            throw new IllegalArgumentException(
                    "Ngày thanh toán không được trước ngày bắt đầu khoản nợ"
            );
        }


        // =====================================================
        // TÍNH CÒN LẠI
        // =====================================================

        BigDecimal remaining =
                getRemainingAmount(debt);


        if (amount.compareTo(remaining) > 0) {

            throw new IllegalArgumentException(
                    "Số tiền thanh toán vượt quá số nợ còn lại"
            );
        }


        // =====================================================
        // LẤY WALLET CỦA USER
        // =====================================================

        Wallet wallet =
                getUserWallet(
                        walletId,
                        user
                );


        // =====================================================
        // BORROWED
        //
        // Mình trả nợ
        // → Wallet -
        // =====================================================

        if (BORROWED.equals(
                debt.getDirection()
        )) {

            validateWalletBalance(
                    wallet,
                    amount
            );

            subtractWalletBalance(
                    wallet,
                    amount
            );
        }


        // =====================================================
        // LENT
        //
        // Người khác trả mình
        // → Wallet +
        // =====================================================

        else {

            addWalletBalance(
                    wallet,
                    amount
            );
        }


        // =====================================================
        // TẠO PAYMENT
        // =====================================================

        DebtPayment payment =
                new DebtPayment();

        payment.setDebt(debt);
        payment.setWallet(wallet);
        payment.setAmount(amount);
        payment.setPaymentDate(paymentDate);
        payment.setNote(
                normalizeNote(note)
        );


        debtPaymentRepository.save(payment);


        walletRepository.save(wallet);


        // =====================================================
        // KIỂM TRA ĐÃ TRẢ ĐỦ CHƯA
        //
        // Vì payment chưa chắc đã flush ngay,
        // tính theo remaining cũ - amount.
        // =====================================================

        BigDecimal remainingAfterPayment =
                remaining.subtract(amount);


        if (remainingAfterPayment
                .compareTo(BigDecimal.ZERO) == 0) {

            debt.setStatus(PAID);

            debt.setCompletedAt(
                    LocalDateTime.now()
            );

            debtRepository.save(debt);
            
            notificationService.createNotification(
                user.getId(),
                "Đã thanh toán hết khoản nợ",
                "Khoản nợ với " + debt.getPersonName()
                        + " đã được thanh toán đầy đủ.",
                NotificationType.DEBT_PAID,
                debt.getId(),
                NotificationReferenceType.DEBT
        );
        }
    }


    // =========================================================
    // 13. LẤY LỊCH SỬ THANH TOÁN
    // =========================================================

    public List<DebtPayment> getPaymentHistory(
            Long debtId,
            String email
    ) {

        Debt debt =
                getDebt(
                        debtId,
                        email
                );

        return debtPaymentRepository
                .findByDebtOrderByPaymentDateDescCreatedAtDesc(
                        debt
                );
    }


    // =========================================================
    // 14. LẤY 1 PAYMENT
    // =========================================================

    public DebtPayment getPayment(
            Long debtId,
            Long paymentId,
            String email
    ) {

        Debt debt =
                getDebt(
                        debtId,
                        email
                );

        return debtPaymentRepository
                .findByIdAndDebt(
                        paymentId,
                        debt
                )
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy lần thanh toán"
                        )
                );
    }


    // =========================================================
    // 15. XÓA PAYMENT
    // =========================================================
    //
    // Xóa payment phải hoàn tác số dư wallet.
    //
    // BORROWED:
    //   payment cũ đã Wallet -
    //   → xóa payment => Wallet +
    //
    // LENT:
    //   payment cũ đã Wallet +
    //   → xóa payment => Wallet -
    //
    // Nếu payment bị xóa khỏi một Debt đã PAID:
    //   Debt quay lại ACTIVE.
    // =========================================================

    @Transactional
    public void deletePayment(
            String email,
            Long debtId,
            Long paymentId
    ) {

        User user =
                getUserByEmail(email);


        Debt debt =
                getDebt(
                        debtId,
                        email
                );


        DebtPayment payment =
                getPayment(
                        debtId,
                        paymentId,
                        email
                );


        Wallet wallet =
                payment.getWallet();


        BigDecimal amount =
                payment.getAmount();


        // =====================================================
        // HOÀN TÁC WALLET
        // =====================================================

        if (BORROWED.equals(
                debt.getDirection()
        )) {

            addWalletBalance(
                    wallet,
                    amount
            );

        } else {

            validateWalletBalance(
                    wallet,
                    amount
            );

            subtractWalletBalance(
                    wallet,
                    amount
            );
        }


        debtPaymentRepository.delete(payment);

        walletRepository.save(wallet);


        // =====================================================
        // DEBT QUAY LẠI ACTIVE
        // =====================================================

        if (PAID.equals(debt.getStatus())) {

            debt.setStatus(ACTIVE);
            debt.setCompletedAt(null);

            debtRepository.save(debt);
        }
    }


    // =========================================================
    // 16. HỦY KHOẢN NỢ
    // =========================================================
    //
    // Không xóa cứng.
    //
    // CANCELLED:
    //   lưu lại lịch sử.
    //
    // Khi hủy:
    //   phải hoàn tác dòng tiền ban đầu
    //   và các payment.
    //
    // Nếu không thể hoàn tác do số dư ví hiện tại không đủ
    // thì từ chối hủy.
    // =========================================================

    @Transactional
    public void cancelDebt(
            Long debtId,
            String email
    ) {

        Debt debt =
                getDebt(
                        debtId,
                        email
                );


        if (CANCELLED.equals(
                debt.getStatus()
        )) {

            throw new IllegalArgumentException(
                    "Khoản nợ đã được hủy"
            );
        }


        // =====================================================
        // LẤY TẤT CẢ PAYMENT
        // =====================================================

        List<DebtPayment> payments =
                debtPaymentRepository
                        .findByDebtOrderByPaymentDateDescCreatedAtDesc(
                                debt
                        );


        // =====================================================
        // KIỂM TRA KHẢ NĂNG HOÀN TÁC TRƯỚC
        //
        // Mục tiêu là tránh thay đổi một phần rồi lỗi giữa chừng.
        // =====================================================

        validateCancelWalletBalances(
                debt,
                payments
        );


        // =====================================================
        // HOÀN TÁC CÁC PAYMENT
        // =====================================================

        for (DebtPayment payment : payments) {

            Wallet wallet =
                    payment.getWallet();

            BigDecimal amount =
                    payment.getAmount();


            if (BORROWED.equals(
                    debt.getDirection()
            )) {

                // Lúc trả nợ:
                // Wallet -
                //
                // Hủy:
                // Wallet +

                addWalletBalance(
                        wallet,
                        amount
                );

            } else {

                // Lúc người khác trả:
                // Wallet +
                //
                // Hủy:
                // Wallet -

                subtractWalletBalance(
                        wallet,
                        amount
                );
            }


            walletRepository.save(wallet);
        }


        // =====================================================
        // HOÀN TÁC KHOẢN NỢ BAN ĐẦU
        // =====================================================

        Wallet initialWallet =
                debt.getWallet();


        BigDecimal originalAmount =
                debt.getOriginalAmount();


        if (BORROWED.equals(
                debt.getDirection()
        )) {

            // Lúc vay:
            // Wallet +
            //
            // Hủy:
            // Wallet -

            subtractWalletBalance(
                    initialWallet,
                    originalAmount
            );

        } else {

            // Lúc cho vay:
            // Wallet -
            //
            // Hủy:
            // Wallet +

            addWalletBalance(
                    initialWallet,
                    originalAmount
            );
        }


        walletRepository.save(initialWallet);


        // =====================================================
        // ĐỔI STATUS
        // =====================================================

        debt.setStatus(CANCELLED);
        debt.setCompletedAt(null);

        debtRepository.save(debt);
    }


    // =========================================================
    // 17. VALIDATE KHẢ NĂNG HỦY
    // =========================================================

    private void validateCancelWalletBalances(
            Debt debt,
            List<DebtPayment> payments
    ) {

        // -----------------------------------------------------
        // BORROWED
        //
        // Hủy khoản vay:
        //
        // initial wallet:
        //   - originalAmount
        //
        // payment wallets:
        //   + payment amount
        //
        // Chỉ initial wallet có nguy cơ thiếu tiền.
        // -----------------------------------------------------

        if (BORROWED.equals(
                debt.getDirection()
        )) {

            Wallet initialWallet =
                    debt.getWallet();


            validateWalletBalance(
                    initialWallet,
                    debt.getOriginalAmount()
            );


            return;
        }


        // -----------------------------------------------------
        // LENT
        //
        // Hủy khoản cho vay:
        //
        // initial wallet:
        //   + originalAmount
        //
        // payment wallets:
        //   - payment amount
        //
        // Vì vậy từng payment wallet phải đủ tiền
        // để hoàn tác.
        // -----------------------------------------------------

        for (DebtPayment payment : payments) {

            validateWalletBalance(
                    payment.getWallet(),
                    payment.getAmount()
            );
        }
    }


    // =========================================================
    // 18. REVERSE EFFECT BAN ĐẦU
    // =========================================================

    private void reverseInitialDebtEffect(
            String direction,
            Wallet wallet,
            BigDecimal amount
    ) {

        if (BORROWED.equals(direction)) {

            // Vay:
            // Wallet +
            //
            // Reverse:
            // Wallet -

            validateWalletBalance(
                    wallet,
                    amount
            );

            subtractWalletBalance(
                    wallet,
                    amount
            );

        } else {

            // Cho vay:
            // Wallet -
            //
            // Reverse:
            // Wallet +

            addWalletBalance(
                    wallet,
                    amount
            );
        }
    }


    // =========================================================
    // 19. APPLY EFFECT BAN ĐẦU
    // =========================================================

    private void applyInitialDebtEffect(
            String direction,
            Wallet wallet,
            BigDecimal amount
    ) {

        if (BORROWED.equals(direction)) {

            addWalletBalance(
                    wallet,
                    amount
            );

        } else {

            validateWalletBalance(
                    wallet,
                    amount
            );

            subtractWalletBalance(
                    wallet,
                    amount
            );
        }
    }


    // =========================================================
    // 20. CỘNG TIỀN VÀO WALLET
    // =========================================================

    private void addWalletBalance(
            Wallet wallet,
            BigDecimal amount
    ) {

        wallet.setBalance(
                wallet.getBalance()
                        .add(amount)
        );
    }


    // =========================================================
    // 21. TRỪ TIỀN KHỎI WALLET
    // =========================================================

    private void subtractWalletBalance(
            Wallet wallet,
            BigDecimal amount
    ) {

        validateWalletBalance(
                wallet,
                amount
        );

        wallet.setBalance(
                wallet.getBalance()
                        .subtract(amount)
        );
    }


    // =========================================================
    // 22. KIỂM TRA SỐ DƯ WALLET
    // =========================================================

    private void validateWalletBalance(
            Wallet wallet,
            BigDecimal amount
    ) {

        BigDecimal balance =
                wallet.getBalance();


        if (balance == null) {

            balance = BigDecimal.ZERO;
        }


        if (balance.compareTo(amount) < 0) {

            throw new IllegalArgumentException(
                    "Số dư ví không đủ để thực hiện giao dịch"
            );
        }
    }


    // =========================================================
    // 23. LẤY WALLET CỦA USER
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


        Wallet wallet =
                walletRepository
                        .findById(walletId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Không tìm thấy ví"
                                )
                        );


        // =====================================================
        // KIỂM TRA WALLET THUỘC USER
        // =====================================================

        if (wallet.getUser() == null
                || wallet.getUser().getId() == null
                || !wallet.getUser()
                        .getId()
                        .equals(user.getId())) {

            throw new IllegalArgumentException(
                    "Ví không thuộc tài khoản của bạn"
            );
        }


        return wallet;
    }


    // =========================================================
    // 24. LẤY USER
    // =========================================================

    private User getUserByEmail(
            String email
    ) {

        if (email == null
                || email.isBlank()) {

            throw new IllegalArgumentException(
                    "Không xác định được tài khoản"
            );
        }


        return userRepository
                .findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy tài khoản"
                        )
                );
    }


    // =========================================================
    // 25. VALIDATE DIRECTION
    // =========================================================

    private void validateDirection(
            String direction
    ) {

        if (!BORROWED.equals(direction)
                && !LENT.equals(direction)) {

            throw new IllegalArgumentException(
                    "Loại khoản nợ không hợp lệ"
            );
        }
    }


    // =========================================================
    // 26. VALIDATE PERSON NAME
    // =========================================================

    private void validatePersonName(
            String personName
    ) {

        if (personName == null
                || personName.isBlank()) {

            throw new IllegalArgumentException(
                    "Tên người liên quan không được để trống"
            );
        }


        if (personName.trim().length() > 100) {

            throw new IllegalArgumentException(
                    "Tên người liên quan không được vượt quá 100 ký tự"
            );
        }
    }


    // =========================================================
    // 27. VALIDATE AMOUNT
    // =========================================================

    private void validateAmount(
            BigDecimal amount
    ) {

        if (amount == null
                || amount.compareTo(
                        BigDecimal.ZERO
                ) <= 0) {

            throw new IllegalArgumentException(
                    "Số tiền phải lớn hơn 0"
            );
        }
    }


    // =========================================================
    // 28. VALIDATE START DATE
    // =========================================================

    private void validateStartDate(
            LocalDate startDate
    ) {

        if (startDate == null) {

            throw new IllegalArgumentException(
                    "Ngày bắt đầu không được để trống"
            );
        }
    }


    // =========================================================
    // 29. VALIDATE DEADLINE
    // =========================================================

    private void validateDeadline(
            LocalDate startDate,
            LocalDate deadline
    ) {

        if (deadline == null) {
            return;
        }


        if (startDate != null
                && deadline.isBefore(startDate)) {

            throw new IllegalArgumentException(
                    "Hạn trả không được trước ngày bắt đầu"
            );
        }
    }


    // =========================================================
    // 30. NORMALIZE DESCRIPTION
    // =========================================================

    private String normalizeDescription(
            String description
    ) {

        if (description == null) {
            return null;
        }


        String value =
                description.trim();


        if (value.isEmpty()) {
            return null;
        }


        if (value.length() > 255) {

            throw new IllegalArgumentException(
                    "Mô tả không được vượt quá 255 ký tự"
            );
        }


        return value;
    }


    // =========================================================
    // 31. NORMALIZE NOTE
    // =========================================================

    private String normalizeNote(
            String note
    ) {

        if (note == null) {
            return null;
        }


        String value =
                note.trim();


        if (value.isEmpty()) {
            return null;
        }


        if (value.length() > 255) {

            throw new IllegalArgumentException(
                    "Ghi chú không được vượt quá 255 ký tự"
            );
        }


        return value;
    }

    // =========================================================
// XÓA VĨNH VIỄN KHOẢN NỢ ĐÃ HỦY
// =========================================================

        @Transactional
        public void deleteCancelledDebt(Long id, String email) {

        // Lấy khoản nợ thuộc đúng người dùng hiện tại
        Debt debt = getDebt(id, email);

        // Chỉ cho phép xóa khoản đã hủy
        if (!"CANCELLED".equals(debt.getStatus())) {
                throw new IllegalArgumentException(
                        "Chỉ được xóa khoản nợ đã hủy."
                );
        }

        // Lấy toàn bộ lịch sử thanh toán của khoản nợ
        List<DebtPayment> payments =
                debtPaymentRepository
                        .findByDebtOrderByPaymentDateDescCreatedAtDesc(debt);

        // Xóa lịch sử trước vì khóa ngoại đang dùng RESTRICT
        debtPaymentRepository.deleteAll(payments);

        // Đảm bảo bản ghi thanh toán được xóa trước khoản nợ
        debtPaymentRepository.flush();

        // Xóa khoản nợ
        debtRepository.delete(debt);
        }

        // =========================================================
        // KIỂM TRA VÀ TẠO THÔNG BÁO KHOẢN NỢ
        // =========================================================

        @Transactional
        public void checkDebtNotifications(String email) {

        User user = getUserByEmail(email);

        LocalDate today = LocalDate.now();
        LocalDate upcomingDate = today.plusDays(3);

        List<Debt> activeDebts =
                debtRepository.findByUserAndStatusOrderByCreatedAtDesc(
                        user,
                        ACTIVE
                );

        for (Debt debt : activeDebts) {

                LocalDate deadline = debt.getDeadline();

                // Không thông báo nếu không có hạn trả
                if (deadline == null) {
                continue;
                }

                // Chỉ thông báo nếu khoản nợ vẫn còn tiền
                BigDecimal remaining = getRemainingAmount(debt);

                if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
                }

                // Quá hạn
                if (deadline.isBefore(today)) {

                notificationService.createNotification(
                        user.getId(),
                        "Khoản nợ đã quá hạn",
                        "Khoản nợ với " + debt.getPersonName()
                                + " đã quá hạn. Số tiền còn lại: "
                                + remaining.toPlainString(),
                        NotificationType.DEBT_OVERDUE,
                        debt.getId(),
                        NotificationReferenceType.DEBT
                );
                }

                // Đến hạn hôm nay
                else if (deadline.isEqual(today)) {

                notificationService.createNotification(
                        user.getId(),
                        "Khoản nợ đến hạn hôm nay",
                        "Khoản nợ với " + debt.getPersonName()
                                + " đến hạn thanh toán hôm nay. Số tiền còn lại: "
                                + remaining.toPlainString(),
                        NotificationType.DEBT_DUE_TODAY,
                        debt.getId(),
                        NotificationReferenceType.DEBT
                );
                }

                // Còn tối đa 3 ngày đến hạn
                else if (!deadline.isAfter(upcomingDate)) {

                notificationService.createNotification(
                        user.getId(),
                        "Khoản nợ sắp đến hạn",
                        "Khoản nợ với " + debt.getPersonName()
                                + " sẽ đến hạn vào ngày " + deadline
                                + ". Số tiền còn lại: "
                                + remaining.toPlainString(),
                        NotificationType.DEBT_UPCOMING,
                        debt.getId(),
                        NotificationReferenceType.DEBT
                );
                }
        }
        }
}