package com.vn.financemanage.repository;

import com.vn.financemanage.entity.Budget;
import com.vn.financemanage.entity.Category;
import com.vn.financemanage.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BudgetRepository
        extends JpaRepository<Budget, Long> {


    // =========================================================
    // LẤY TẤT CẢ BUDGET CỦA USER
    // =========================================================

    List<Budget> findByUserOrderByStartDateDescCreatedAtDesc(
            User user
    );

    List<Budget> findByUserOrderByCreatedAtDesc(User user);


    // =========================================================
    // LẤY 1 BUDGET PHẢI THUỘC USER
    // =========================================================

    Optional<Budget> findByIdAndUser(
            Long id,
            User user
    );


    // =========================================================
    // KIỂM TRA BUDGET BỊ CHỒNG THỜI GIAN
    //
    // Cùng:
    // - user
    // - category
    //
    // thì không được có 2 khoảng thời gian giao nhau.
    //
    // Ví dụ:
    //
    // 01/10 -> 31/10
    //
    // không được tạo:
    // 15/10 -> 15/11
    // =========================================================

    @Query("""
        SELECT CASE
                WHEN COUNT(b) > 0 THEN TRUE
                ELSE FALSE
               END
        FROM Budget b
        WHERE b.user = :user
          AND b.category = :category
          AND b.startDate <= :endDate
          AND b.endDate >= :startDate
          AND (:budgetId IS NULL OR b.id <> :budgetId)
    """)
    boolean existsOverlappingBudget(
            @Param("user") User user,
            @Param("category") Category category,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("budgetId") Long budgetId
    );

    List<Budget> findByUserAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
        User user,
         LocalDate startDate,
        LocalDate endDate
);
}