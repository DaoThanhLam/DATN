package com.vn.financemanage.service;

import com.vn.financemanage.entity.Category;
import com.vn.financemanage.entity.NotificationReferenceType;
import com.vn.financemanage.entity.NotificationType;
import com.vn.financemanage.entity.Transaction;
import com.vn.financemanage.entity.User;
import com.vn.financemanage.entity.Wallet;
import com.vn.financemanage.repository.CategoryRepository;
import com.vn.financemanage.repository.TransactionRepository;
import com.vn.financemanage.repository.UserRepository;
import com.vn.financemanage.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.text.NumberFormat;
import com.vn.financemanage.service.NotificationService;
import com.vn.financemanage.entity.NotificationType;
import com.vn.financemanage.entity.NotificationReferenceType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final CategoryRepository categoryRepository;
    private final BudgetService budgetService;
    private final NotificationService notificationService;


    public TransactionService(
            TransactionRepository transactionRepository,
            UserRepository userRepository,
            WalletRepository walletRepository,
            CategoryRepository categoryRepository,
             BudgetService budgetService,
             NotificationService notificationService
    ) {

        this.transactionRepository =
                transactionRepository;

        this.userRepository =
                userRepository;

        this.walletRepository =
                walletRepository;

        this.categoryRepository =
                categoryRepository;
        this.budgetService = budgetService;
         this.notificationService = notificationService;
    }

    private String formatCurrency(BigDecimal amount) {
        NumberFormat formatter = NumberFormat.getNumberInstance(
                Locale.forLanguageTag("vi-VN")
        );

        formatter.setMaximumFractionDigits(2);
        formatter.setMinimumFractionDigits(0);

        return formatter.format(amount) + "đ";
        }


    // =========================================================
    // GET ALL
    // =========================================================

    @Transactional(readOnly = true)
    public List<Transaction> getTransactions(
            String email
    ) {

        User user =
                getUserByEmail(email);


        return transactionRepository
                .findByUserOrderByTransactionDateDescCreatedAtDesc(
                        user
                );
    }
    @Transactional(readOnly = true)
        public List<Transaction> getTransactionsByDateRange(
                String email,
                LocalDate startDate,
                LocalDate endDate
        ) {
        User user = getUserByEmail(email);

        return transactionRepository.findByUserAndDateRange(
                user,
                startDate,
                endDate
        );
        }


    // =========================================================
    // GET ONE
    // =========================================================

    @Transactional(readOnly = true)
    public Transaction getTransaction(
            Long id,
            String email
    ) {

        User user =
                getUserByEmail(email);


        return transactionRepository
                .findByIdAndUser(
                        id,
                        user
                )
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy giao dịch"
                        )
                );
    }


    // =========================================================
    // GET WALLETS
    // =========================================================

    @Transactional(readOnly = true)
    public List<Wallet> getWallets(
            String email
    ) {

        User user =
                getUserByEmail(email);


        return walletRepository
                .findByUserOrderByCreatedAtDesc(
                        user
                );
    }


    // =========================================================
    // GET ACTIVE CATEGORIES
    // =========================================================

    @Transactional(readOnly = true)
    public List<Category> getActiveCategories(
            String type
    ) {

        String normalizedType =
                normalize(type);


        if (!"INCOME".equals(normalizedType)
                && !"EXPENSE".equals(normalizedType)) {

            throw new IllegalArgumentException(
                    "Loại giao dịch không hợp lệ"
            );
        }


        return categoryRepository
                .findByTypeAndStatusOrderByNameAsc(
                        normalizedType,
                        "ACTIVE"
                );
    }


    // =========================================================
    // GET EXPENSES FOR REFUND
    // =========================================================

    @Transactional(readOnly = true)
    public List<Transaction>
    getExpenseTransactionsForRefund(
            String email
    ) {

        User user =
                getUserByEmail(email);


        return transactionRepository
                .findByUserAndTypeAndTransactionSubtypeOrderByTransactionDateDescCreatedAtDesc(
                        user,
                        "EXPENSE",
                        "NORMAL"
                );
    }


    // =========================================================
    // CREATE
    //
    // return:
    // null  = thành công
    //
    // String = lỗi cần hiển thị trên form
    // =========================================================

    @Transactional
    public String createTransaction(
            String email,
            Long walletId,
            Long categoryId,
            String type,
            String transactionSubtype,
            Long relatedTransactionId,
            BigDecimal amount,
            String description,
            LocalDate transactionDate
    ) {

        User user =
                getUserByEmail(email);


        String normalizedType =
                normalize(type);


        String normalizedSubtype =
                normalizeSubtype(
                        transactionSubtype
                );


        // =====================================================
        // BASIC VALIDATION
        // =====================================================

        validateTransaction(
                normalizedType,
                normalizedSubtype,
                amount,
                transactionDate,
                description
        );


        // =====================================================
        // WALLET
        // =====================================================

        Wallet wallet =
                walletRepository
                        .findByIdAndUser(
                                walletId,
                                user
                        )
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Ví không tồn tại hoặc không thuộc tài khoản"
                                )
                        );


        // =====================================================
        // CATEGORY
        // =====================================================

        Category category;

        Transaction relatedTransaction =
                null;


        // =====================================================
        // REFUND
        // =====================================================

        if ("REFUND".equals(
                normalizedSubtype
        )) {

            if (relatedTransactionId == null) {

                throw new IllegalArgumentException(
                        "Vui lòng chọn khoản chi cần hoàn tiền"
                );
            }


            relatedTransaction =
                    getTransaction(
                            relatedTransactionId,
                            email
                    );


            // =================================================
            // KIỂM TRA REFUND
            // =================================================

            String refundError =
                    validateRefund(
                            user,
                            relatedTransaction,
                            null,
                            amount,
                            transactionDate
                    );


            // =================================================
            // CHỈ TRƯỜNG HỢP VƯỢT TIỀN
            // THÌ TRẢ VỀ FORM
            // =================================================

            if (refundError != null) {

                return refundError;
            }


            // =================================================
            // CATEGORY REFUND
            // LUÔN LẤY TỪ KHOẢN CHI GỐC
            // =================================================

            category =
                    relatedTransaction.getCategory();
        }

        // =====================================================
        // NORMAL
        // =====================================================

        else {

            category =
                    categoryRepository
                            .findById(categoryId)
                            .orElseThrow(() ->
                                    new IllegalArgumentException(
                                            "Không tìm thấy danh mục"
                                    )
                            );


            validateCategory(
                    category,
                    normalizedType
            );
        }


        // =====================================================
        // EXPENSE BALANCE
        // =====================================================

        if ("EXPENSE".equals(
                normalizedType
        )
                && wallet.getBalance()
                        .compareTo(amount) < 0) {

            throw new IllegalArgumentException(
                    "Số dư ví không đủ để thực hiện giao dịch"
            );
        }


        // =====================================================
        // CREATE TRANSACTION
        // =====================================================

        Transaction transaction =
                new Transaction();


        transaction.setUser(user);

        transaction.setWallet(wallet);

        transaction.setCategory(category);

        transaction.setType(
                normalizedType
        );

        transaction.setTransactionSubtype(
                normalizedSubtype
        );

        transaction.setRelatedTransaction(
                relatedTransaction
        );

        transaction.setAmount(amount);

        transaction.setDescription(
                normalizeDescription(
                        description
                )
        );

        transaction.setTransactionDate(
                transactionDate
        );


        // =====================================================
        // UPDATE WALLET
        // =====================================================

        updateWalletBalance(
                wallet,
                normalizedType,
                amount
        );


        // =====================================================
        // SAVE
        // =====================================================

        transactionRepository.save(
                transaction
        );


        walletRepository.save(
                wallet
        );

        // Tạo thông báo khi ghi nhận giao dịch
        String formattedAmount = formatCurrency(amount);

        // Lấy số dư ví sau khi đã cập nhật giao dịch
        String currentBalance = formatCurrency(wallet.getBalance());

        String title;
        String message;
        NotificationType notificationType;

        if ("REFUND".equals(normalizedSubtype)) {

        title = "Số dư ví tăng";
        message = "Bạn vừa nhận khoản hoàn tiền "
                + formattedAmount
                + " vào ví "
                + wallet.getName()
                + ". Số dư ví đã tăng. "
                + "Số dư hiện tại: "
                + currentBalance
                + ".";

        notificationType = NotificationType.TRANSACTION_INCOME;

        } else if ("INCOME".equals(normalizedType)) {

        title = "Số dư ví tăng";
        message = "Bạn vừa ghi nhận khoản thu nhập "
                + formattedAmount
                + " vào ví "
                + wallet.getName()
                + ". Số dư ví đã tăng. "
                + "Số dư hiện tại: "
                + currentBalance
                + ".";

        notificationType = NotificationType.TRANSACTION_INCOME;

        } else {

        title = "Số dư ví giảm";
        message = "Bạn vừa ghi nhận khoản chi tiêu "
                + formattedAmount
                + " từ ví "
                + wallet.getName()
                + ". Số dư ví đã giảm. "
                + "Số dư hiện tại: "
                + currentBalance
                + ".";

        notificationType = NotificationType.TRANSACTION_EXPENSE;
        }

        notificationService.createNotification(
                user.getId(),
                title,
                message,
                notificationType,
                transaction.getId(),
                NotificationReferenceType.TRANSACTION
        );


        if ("EXPENSE".equals(normalizedType) || "REFUND".equals(normalizedSubtype)) {
                budgetService.checkBudgetNotifications(
                        email,
                        transactionDate
                );
        }


        // =====================================================
        // SUCCESS
        // =====================================================

        return null;
    }


    // =========================================================
    // UPDATE
    //
    // return:
    // null  = thành công
    //
    // String = lỗi cần hiển thị trên form
    // =========================================================

    @Transactional
    public String updateTransaction(
            Long id,
            String email,
            Long walletId,
            Long categoryId,
            String type,
            String transactionSubtype,
            Long relatedTransactionId,
            BigDecimal amount,
            String description,
            LocalDate transactionDate
    ) {

        User user =
                getUserByEmail(email);


        String normalizedType =
                normalize(type);


        String normalizedSubtype =
                normalizeSubtype(
                        transactionSubtype
                );


        // =====================================================
        // BASIC VALIDATION
        // =====================================================

        validateTransaction(
                normalizedType,
                normalizedSubtype,
                amount,
                transactionDate,
                description
        );


        // =====================================================
        // TRANSACTION CŨ
        // =====================================================

        Transaction transaction =
                transactionRepository
                        .findByIdAndUser(
                                id,
                                user
                        )
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Không tìm thấy giao dịch"
                                )
                        );


        // =====================================================
        // WALLET MỚI
        // =====================================================

        Wallet newWallet =
                walletRepository
                        .findByIdAndUser(
                                walletId,
                                user
                        )
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Ví không tồn tại hoặc không thuộc tài khoản"
                                )
                        );
        LocalDate oldTransactionDate =
        transaction.getTransactionDate();

        String oldType = transaction.getType();

        String oldSubtype =
                transaction.getTransactionSubtype();


        // =====================================================
        // CATEGORY
        // =====================================================

        Category category;

        Transaction newRelatedTransaction =
                null;


        // =====================================================
        // REFUND
        // =====================================================

        if ("REFUND".equals(
                normalizedSubtype
        )) {

            if (relatedTransactionId == null) {

                throw new IllegalArgumentException(
                        "Vui lòng chọn khoản chi cần hoàn tiền"
                );
            }


            if (id.equals(
                    relatedTransactionId
            )) {

                throw new IllegalArgumentException(
                        "Không thể hoàn tiền cho chính giao dịch này"
                );
            }


            newRelatedTransaction =
                    getTransaction(
                            relatedTransactionId,
                            email
                    );


            // =================================================
            // KIỂM TRA REFUND
            // =================================================

            String refundError =
                    validateRefund(
                            user,
                            newRelatedTransaction,
                            id,
                            amount,
                            transactionDate
                    );


            // =================================================
            // REFUND VƯỢT MỨC
            // → TRẢ LỖI VỀ FORM
            // =================================================

            if (refundError != null) {

                return refundError;
            }


            // =================================================
            // CATEGORY = CATEGORY KHOẢN CHI GỐC
            // =================================================

            category =
                    newRelatedTransaction
                            .getCategory();
        }

        // =====================================================
        // NORMAL
        // =====================================================

        else {

            category =
                    categoryRepository
                            .findById(categoryId)
                            .orElseThrow(() ->
                                    new IllegalArgumentException(
                                            "Không tìm thấy danh mục"
                                    )
                            );


            validateCategory(
                    category,
                    normalizedType
            );
        }


        // =====================================================
        // KIỂM TRA KHOẢN CHI GỐC
        // =====================================================

        validateOriginalTransactionUpdate(
                user,
                transaction,
                category,
                normalizedType,
                normalizedSubtype,
                amount,
                transactionDate
        );


        // =====================================================
        // OLD WALLET
        // =====================================================

        Wallet oldWallet =
                transaction.getWallet();


        // =====================================================
        // 1. HOÀN TÁC GIAO DỊCH CŨ
        // =====================================================

        reverseWalletBalance(
                oldWallet,
                transaction.getType(),
                transaction.getAmount()
        );


        // =====================================================
        // 2. CHECK WALLET MỚI
        // =====================================================

        if ("EXPENSE".equals(
                normalizedType
        )
                && newWallet.getBalance()
                        .compareTo(amount) < 0) {

            throw new IllegalArgumentException(
                    "Số dư ví không đủ để thực hiện giao dịch mới"
            );
        }


        // =====================================================
        // 3. ÁP DỤNG GIAO DỊCH MỚI
        // =====================================================

        updateWalletBalance(
                newWallet,
                normalizedType,
                amount
        );


        // =====================================================
        // 4. UPDATE ENTITY
        // =====================================================

        transaction.setWallet(
                newWallet
        );

        transaction.setCategory(
                category
        );

        transaction.setType(
                normalizedType
        );

        transaction.setTransactionSubtype(
                normalizedSubtype
        );

        transaction.setRelatedTransaction(
                newRelatedTransaction
        );

        transaction.setAmount(
                amount
        );

        transaction.setDescription(
                normalizeDescription(
                        description
                )
        );

        transaction.setTransactionDate(
                transactionDate
        );


        // =====================================================
        // 5. SAVE
        // =====================================================

        transactionRepository.save(
                transaction
        );
        // Kiểm tra lại ngân sách bị ảnh hưởng bởi giao dịch cũ
        if ("EXPENSE".equals(oldType)
                || "REFUND".equals(oldSubtype)) {

        budgetService.checkBudgetNotifications(
                email,
                oldTransactionDate
        );
        }

        // Kiểm tra ngân sách theo giao dịch mới
        if ("EXPENSE".equals(normalizedType)
                || "REFUND".equals(normalizedSubtype)) {

        budgetService.checkBudgetNotifications(
                email,
                transactionDate
        );
        }


        walletRepository.save(
                oldWallet
        );


        if (!oldWallet.getId().equals(
                newWallet.getId()
        )) {

            walletRepository.save(
                    newWallet
            );
        }


        // =====================================================
        // SUCCESS
        // =====================================================

        return null;
    }


    // =========================================================
    // DELETE
    // =========================================================

    @Transactional
    public void deleteTransaction(
            Long id,
            String email
    ) {

        User user =
                getUserByEmail(email);


        Transaction transaction =
                transactionRepository
                        .findByIdAndUser(
                                id,
                                user
                        )
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Không tìm thấy giao dịch"
                                )
                        );


        // =====================================================
        // KHÔNG CHO XÓA KHOẢN CHI ĐÃ CÓ REFUND
        // =====================================================

        long refundCount =
                transactionRepository
                        .countRefundByOriginalTransaction(
                                user,
                                id
                        );


        if (refundCount > 0) {

            throw new IllegalArgumentException(
                    "Không thể xóa khoản chi đã có giao dịch hoàn tiền"
            );
        }


        // =====================================================
        // WALLET
        // =====================================================

        Wallet wallet =
                transaction.getWallet();


        // =====================================================
        // HOÀN TÁC
        // =====================================================

        reverseWalletBalance(
                wallet,
                transaction.getType(),
                transaction.getAmount()
        );


        walletRepository.save(
                wallet
        );


        // =====================================================
        // DELETE
        // =====================================================

        transactionRepository.delete(
                transaction
        );
    }


    // =========================================================
    // VALIDATE REFUND
    //
    // return null:
    //     hợp lệ
    //
    // return String:
    //     lỗi vượt số tiền hoàn
    //
    // Các lỗi nghiệp vụ khác vẫn throw exception.
    // =========================================================

    private String validateRefund(
            User user,
            Transaction originalTransaction,
            Long currentRefundId,
            BigDecimal refundAmount,
            LocalDate refundDate
    ) {

        // =====================================================
        // USER
        // =====================================================

        if (!originalTransaction
                .getUser()
                .getId()
                .equals(user.getId())) {

            throw new IllegalArgumentException(
                    "Khoản chi không thuộc tài khoản của bạn"
            );
        }


        // =====================================================
        // ORIGINAL TYPE
        // =====================================================

        if (!"EXPENSE".equals(
                originalTransaction.getType()
        )) {

            throw new IllegalArgumentException(
                    "Giao dịch được hoàn phải là khoản chi"
            );
        }


        // =====================================================
        // ORIGINAL SUBTYPE
        // =====================================================

        if (!"NORMAL".equals(
                originalTransaction
                        .getTransactionSubtype()
        )) {

            throw new IllegalArgumentException(
                    "Chỉ có thể hoàn tiền cho khoản chi bình thường"
            );
        }


        // =====================================================
        // REFUND DATE
        // =====================================================

        if (refundDate.isBefore(
                originalTransaction.getTransactionDate()
        )) {

            throw new IllegalArgumentException(
                    "Ngày hoàn tiền không được trước ngày khoản chi"
            );
        }


        // =====================================================
        // TỔNG REFUND ĐÃ CÓ
        // =====================================================

        BigDecimal refundedAmount;


        if (currentRefundId == null) {

            refundedAmount =
                    transactionRepository
                            .sumRefundAmountByOriginalTransaction(
                                    user,
                                    originalTransaction.getId()
                            );

        } else {

            refundedAmount =
                    transactionRepository
                            .sumRefundAmountExcludingTransaction(
                                    user,
                                    originalTransaction.getId(),
                                    currentRefundId
                            );
        }


        if (refundedAmount == null) {

            refundedAmount =
                    BigDecimal.ZERO;
        }


        // =====================================================
        // SỐ TIỀN CÓ THỂ HOÀN CÒN LẠI
        // =====================================================

        BigDecimal remainingRefund =
                originalTransaction
                        .getAmount()
                        .subtract(
                                refundedAmount
                        );


        // =====================================================
        // REFUND VƯỢT MỨC
        //
        // KHÔNG THROW
        //
        // CHỈ TRẢ VỀ MESSAGE
        // =====================================================

        if (refundAmount.compareTo(
                remainingRefund
        ) > 0) {

            return "Số tiền hoàn vượt quá số tiền chi còn được hoàn.";
        }


        return null;
    }


    // =========================================================
    // VALIDATE ORIGINAL TRANSACTION UPDATE
    // =========================================================

    private void validateOriginalTransactionUpdate(
            User user,
            Transaction transaction,
            Category newCategory,
            String newType,
            String newSubtype,
            BigDecimal newAmount,
            LocalDate newTransactionDate
    ) {

        // Chỉ xử lý khi transaction hiện tại là
        // EXPENSE NORMAL.

        if (!"EXPENSE".equals(
                transaction.getType()
        )) {

            return;
        }


        if (!"NORMAL".equals(
                transaction.getTransactionSubtype()
        )) {

            return;
        }


        // =====================================================
        // CÓ REFUND?
        // =====================================================

        long refundCount =
                transactionRepository
                        .countRefundByOriginalTransaction(
                                user,
                                transaction.getId()
                        );


        if (refundCount == 0) {

            return;
        }


        // =====================================================
        // KHÔNG ĐƯỢC ĐỔI LOẠI
        // =====================================================

        if (!"EXPENSE".equals(newType)
                || !"NORMAL".equals(newSubtype)) {

            throw new IllegalArgumentException(
                    "Khoản chi đã có hoàn tiền nên không thể đổi loại giao dịch"
            );
        }


        // =====================================================
        // KHÔNG ĐƯỢC ĐỔI CATEGORY
        // =====================================================

        if (!transaction
                .getCategory()
                .getId()
                .equals(
                        newCategory.getId()
                )) {

            throw new IllegalArgumentException(
                    "Khoản chi đã có hoàn tiền nên không thể đổi danh mục"
            );
        }


        // =====================================================
        // TỔNG REFUND
        // =====================================================

        BigDecimal totalRefund =
                transactionRepository
                        .sumRefundAmountByOriginalTransaction(
                                user,
                                transaction.getId()
                        );


        if (totalRefund == null) {

            totalRefund =
                    BigDecimal.ZERO;
        }


        // =====================================================
        // AMOUNT KHÔNG ĐƯỢC NHỎ HƠN REFUND
        // =====================================================

        if (newAmount.compareTo(
                totalRefund
        ) < 0) {

            throw new IllegalArgumentException(
                    "Số tiền chi mới không được nhỏ hơn tổng tiền đã hoàn: "
                    + totalRefund
            );
        }


        // =====================================================
        // NGÀY CHI KHÔNG ĐƯỢC SAU NGÀY REFUND
        // =====================================================

        long refundBeforeDate =
                transactionRepository
                        .countRefundBeforeTransactionDate(
                                user,
                                transaction.getId(),
                                newTransactionDate
                        );


        if (refundBeforeDate > 0) {

            throw new IllegalArgumentException(
                    "Không thể đổi ngày chi thành sau ngày đã hoàn tiền"
            );
        }
    }


    // =========================================================
    // VALIDATE TRANSACTION
    // =========================================================

    private void validateTransaction(
            String type,
            String subtype,
            BigDecimal amount,
            LocalDate transactionDate,
            String description
    ) {

        // TYPE

        if (!"INCOME".equals(type)
                && !"EXPENSE".equals(type)) {

            throw new IllegalArgumentException(
                    "Loại giao dịch không hợp lệ"
            );
        }


        // SUBTYPE

        if (!"NORMAL".equals(subtype)
                && !"REFUND".equals(subtype)) {

            throw new IllegalArgumentException(
                    "Loại khoản thu không hợp lệ"
            );
        }


        // REFUND PHẢI LÀ INCOME

        if ("REFUND".equals(subtype)
                && !"INCOME".equals(type)) {

            throw new IllegalArgumentException(
                    "Giao dịch hoàn tiền phải là khoản thu"
            );
        }


        // EXPENSE KHÔNG ĐƯỢC REFUND

        if ("EXPENSE".equals(type)
                && "REFUND".equals(subtype)) {

            throw new IllegalArgumentException(
                    "Khoản chi không thể là giao dịch hoàn tiền"
            );
        }


        // AMOUNT

        if (amount == null
                || amount.compareTo(
                BigDecimal.ZERO
        ) <= 0) {

            throw new IllegalArgumentException(
                    "Số tiền phải lớn hơn 0"
            );
        }


        // DATE

        if (transactionDate == null) {

            throw new IllegalArgumentException(
                    "Ngày giao dịch không được để trống"
            );
        }


        // DESCRIPTION

        if (description != null
                && description.length() > 255) {

            throw new IllegalArgumentException(
                    "Mô tả không được vượt quá 255 ký tự"
            );
        }
    }


    // =========================================================
    // VALIDATE CATEGORY
    // =========================================================

    private void validateCategory(
            Category category,
            String transactionType
    ) {

        if (!"ACTIVE".equals(
                category.getStatus()
        )) {

            throw new IllegalArgumentException(
                    "Danh mục này đã bị vô hiệu hóa"
            );
        }


        if (!transactionType.equals(
                category.getType()
        )) {

            throw new IllegalArgumentException(
                    "Loại danh mục không phù hợp với loại giao dịch"
            );
        }
    }


    // =========================================================
    // UPDATE WALLET
    // =========================================================

    private void updateWalletBalance(
            Wallet wallet,
            String type,
            BigDecimal amount
    ) {

        if ("INCOME".equals(type)) {

            wallet.setBalance(
                    wallet.getBalance()
                            .add(amount)
            );

            return;
        }


        if ("EXPENSE".equals(type)) {

            if (wallet.getBalance()
                    .compareTo(amount) < 0) {

                throw new IllegalArgumentException(
                        "Số dư ví không đủ"
                );
            }


            wallet.setBalance(
                    wallet.getBalance()
                            .subtract(amount)
            );

            return;
        }


        throw new IllegalArgumentException(
                "Loại giao dịch không hợp lệ"
        );
    }


    // =========================================================
    // REVERSE WALLET
    // =========================================================

    private void reverseWalletBalance(
            Wallet wallet,
            String type,
            BigDecimal amount
    ) {

        if ("EXPENSE".equals(type)) {

            wallet.setBalance(
                    wallet.getBalance()
                            .add(amount)
            );

            return;
        }


        if ("INCOME".equals(type)) {

            if (wallet.getBalance()
                    .compareTo(amount) < 0) {

                throw new IllegalArgumentException(
                        "Không thể hoàn tác vì số dư ví hiện tại không đủ"
                );
            }


            wallet.setBalance(
                    wallet.getBalance()
                            .subtract(amount)
            );

            return;
        }


        throw new IllegalArgumentException(
                "Loại giao dịch không hợp lệ"
        );
    }


    // =========================================================
    // NORMALIZE
    // =========================================================

    private String normalize(
            String value
    ) {

        if (value == null
                || value.trim().isEmpty()) {

            return "";
        }


        return value
                .trim()
                .toUpperCase(
                        Locale.ROOT
                );
    }


    // =========================================================
    // NORMALIZE SUBTYPE
    // =========================================================

    private String normalizeSubtype(
            String value
    ) {

        if (value == null
                || value.trim().isEmpty()) {

            return "NORMAL";
        }


        return value
                .trim()
                .toUpperCase(
                        Locale.ROOT
                );
    }


    // =========================================================
    // NORMALIZE DESCRIPTION
    // =========================================================

    private String normalizeDescription(
            String description
    ) {

        if (description == null) {

            return null;
        }


        String value =
                description.trim();


        return value.isEmpty()
                ? null
                : value;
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
}