package com.vn.financemanage.repository;

import com.vn.financemanage.entity.Debt;
import com.vn.financemanage.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DebtRepository
        extends JpaRepository<Debt, Long> {


    // =========================================================
    // TẤT CẢ KHOẢN NỢ CỦA USER
    // =========================================================

    List<Debt> findByUserOrderByCreatedAtDesc(
            User user
    );


    // =========================================================
    // KHOẢN NỢ CỦA USER THEO STATUS
    // =========================================================

    List<Debt> findByUserAndStatusOrderByCreatedAtDesc(
            User user,
            String status
    );


    // =========================================================
    // TÌM KHOẢN NỢ
    // PHẢI THUỘC USER
    // =========================================================

    Optional<Debt> findByIdAndUser(
            Long id,
            User user
    );
    // Kiểm tra ví có đang được sử dụng trong khoản nợ không
    boolean existsByWallet_Id(Long walletId);
}