package com.vn.financemanage.repository;

import com.vn.financemanage.entity.Transaction;
import com.vn.financemanage.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository
        extends JpaRepository<Transaction, Long> {


    // =========================================================
    // DANH SÁCH GIAO DỊCH
    // =========================================================

    List<Transaction>
    findByUserOrderByTransactionDateDescCreatedAtDesc(
            User user
    );

    @Query("""
    SELECT t
    FROM Transaction t
    WHERE t.user = :user
      AND (:startDate IS NULL OR t.transactionDate >= :startDate)
      AND (:endDate IS NULL OR t.transactionDate <= :endDate)
        ORDER BY t.transactionDate DESC, t.createdAt DESC
        """)
        List<Transaction> findByUserAndDateRange(
                @Param("user") User user,
                @Param("startDate") LocalDate startDate,
                @Param("endDate") LocalDate endDate
        );


    // =========================================================
    // LẤY 1 GIAO DỊCH CỦA USER
    // =========================================================

    Optional<Transaction> findByIdAndUser(
            Long id,
            User user
    );


    // =========================================================
    // CÁC KHOẢN CHI CÓ THỂ LÀ GỐC REFUND
    //
    // EXPENSE + NORMAL
    // =========================================================

    List<Transaction>
    findByUserAndTypeAndTransactionSubtypeOrderByTransactionDateDescCreatedAtDesc(
            User user,
            String type,
            String transactionSubtype
    );


    // =========================================================
    // TỔNG CHI NORMAL CHO BUDGET
    // =========================================================

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0)
        FROM Transaction t
        WHERE t.user = :user
          AND t.category.id = :categoryId
          AND t.type = 'EXPENSE'
          AND t.transactionSubtype = 'NORMAL'
          AND t.transactionDate BETWEEN :startDate AND :endDate
    """)
    BigDecimal sumExpenseByBudget(
            @Param("user") User user,
            @Param("categoryId") Long categoryId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );


    // =========================================================
    // TỔNG REFUND CHO BUDGET
    //
    // Không lấy category của REFUND.
    //
    // Lấy category của EXPENSE gốc thông qua:
    //
    // refund.relatedTransaction.category
    // =========================================================

    @Query("""
        SELECT COALESCE(SUM(r.amount), 0)
        FROM Transaction r
        JOIN r.relatedTransaction e
        WHERE r.user = :user
          AND e.user = :user
          AND r.type = 'INCOME'
          AND r.transactionSubtype = 'REFUND'
          AND e.type = 'EXPENSE'
          AND e.transactionSubtype = 'NORMAL'
          AND e.category.id = :categoryId
          AND e.transactionDate BETWEEN :startDate AND :endDate
    """)
    BigDecimal sumRefundByBudget(
            @Param("user") User user,
            @Param("categoryId") Long categoryId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );


    // =========================================================
    // TỔNG REFUND ĐÃ CÓ CHO 1 KHOẢN CHI
    // =========================================================

    @Query("""
        SELECT COALESCE(SUM(r.amount), 0)
        FROM Transaction r
        WHERE r.user = :user
          AND r.relatedTransaction.id = :transactionId
          AND r.type = 'INCOME'
          AND r.transactionSubtype = 'REFUND'
    """)
    BigDecimal sumRefundAmountByOriginalTransaction(
            @Param("user") User user,
            @Param("transactionId") Long transactionId
    );


    // =========================================================
    // TỔNG REFUND CHO KHOẢN CHI
    // NHƯNG BỎ QUA REFUND ĐANG SỬA
    // =========================================================

    @Query("""
        SELECT COALESCE(SUM(r.amount), 0)
        FROM Transaction r
        WHERE r.user = :user
          AND r.relatedTransaction.id = :transactionId
          AND r.type = 'INCOME'
          AND r.transactionSubtype = 'REFUND'
          AND r.id <> :refundId
    """)
    BigDecimal sumRefundAmountExcludingTransaction(
            @Param("user") User user,
            @Param("transactionId") Long transactionId,
            @Param("refundId") Long refundId
    );


    // =========================================================
    // ĐẾM REFUND CỦA KHOẢN CHI
    // =========================================================

    @Query("""
        SELECT COUNT(r)
        FROM Transaction r
        WHERE r.user = :user
          AND r.relatedTransaction.id = :transactionId
          AND r.type = 'INCOME'
          AND r.transactionSubtype = 'REFUND'
    """)
    long countRefundByOriginalTransaction(
            @Param("user") User user,
            @Param("transactionId") Long transactionId
    );


    // =========================================================
    // KIỂM TRA CÓ REFUND NÀO TRƯỚC NGÀY MỚI CỦA KHOẢN CHI
    // =========================================================

    @Query("""
        SELECT COUNT(r)
        FROM Transaction r
        WHERE r.user = :user
          AND r.relatedTransaction.id = :transactionId
          AND r.type = 'INCOME'
          AND r.transactionSubtype = 'REFUND'
          AND r.transactionDate < :newTransactionDate
    """)
    long countRefundBeforeTransactionDate(
            @Param("user") User user,
            @Param("transactionId") Long transactionId,
            @Param("newTransactionDate") LocalDate newTransactionDate
    );
        // =========================================================
        // DANH SÁCH CHI TIÊU NORMAL THEO NGÂN SÁCH
        // =========================================================

        @Query("""
        SELECT t
        FROM Transaction t
        WHERE t.user = :user
        AND t.category.id = :categoryId
        AND t.type = 'EXPENSE'
        AND t.transactionSubtype = 'NORMAL'
        AND t.transactionDate BETWEEN :startDate AND :endDate
        ORDER BY t.transactionDate DESC, t.createdAt DESC
        """)
        List<Transaction> findExpensesByBudget(
                @Param("user") User user,
                @Param("categoryId") Long categoryId,
                @Param("startDate") LocalDate startDate,
                @Param("endDate") LocalDate endDate
        );


        // =========================================================
        // DANH SÁCH HOÀN TIỀN CỦA CÁC KHOẢN CHI THUỘC NGÂN SÁCH
        // Lọc theo danh mục và ngày của giao dịch chi tiêu gốc.
        // =========================================================

        @Query("""
        SELECT r
        FROM Transaction r
        JOIN r.relatedTransaction e
        WHERE r.user = :user
        AND e.user = :user
        AND r.type = 'INCOME'
        AND r.transactionSubtype = 'REFUND'
        AND e.type = 'EXPENSE'
        AND e.transactionSubtype = 'NORMAL'
        AND e.category.id = :categoryId
        AND e.transactionDate BETWEEN :startDate AND :endDate
        ORDER BY r.transactionDate DESC, r.createdAt DESC
        """)
        List<Transaction> findRefundsByBudget(
                @Param("user") User user,
                @Param("categoryId") Long categoryId,
                @Param("startDate") LocalDate startDate,
                @Param("endDate") LocalDate endDate
        );

        // Kiểm tra ví có đang được sử dụng trong giao dịch không
        boolean existsByWallet_Id(Long walletId);
}