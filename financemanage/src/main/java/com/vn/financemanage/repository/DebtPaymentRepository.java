package com.vn.financemanage.repository;

import com.vn.financemanage.entity.Debt;
import com.vn.financemanage.entity.DebtPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface DebtPaymentRepository
        extends JpaRepository<DebtPayment, Long> {


    // =========================================================
    // LỊCH SỬ THANH TOÁN CỦA MỘT KHOẢN NỢ
    // =========================================================

    List<DebtPayment> findByDebtOrderByPaymentDateDescCreatedAtDesc(
            Debt debt
    );


    // =========================================================
    // TÍNH TỔNG TIỀN ĐÃ THANH TOÁN
    // =========================================================

    @Query("""
        SELECT COALESCE(SUM(p.amount), 0)
        FROM DebtPayment p
        WHERE p.debt = :debt
    """)
    BigDecimal sumAmountByDebt(
            @Param("debt") Debt debt
    );


    // =========================================================
    // TÌM PAYMENT VÀ PHẢI THUỘC ĐÚNG DEBT
    // =========================================================

    Optional<DebtPayment> findByIdAndDebt(
            Long id,
            Debt debt
    );


    // =========================================================
    // ĐẾM PAYMENT
    // DÙNG KHI KIỂM TRA CÓ LỊCH SỬ THANH TOÁN HAY CHƯA
    // =========================================================

    long countByDebt(
            Debt debt
    );
    boolean existsByWallet_Id(Long walletId);
}