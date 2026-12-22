
package com.vn.financemanage.repository;

import com.vn.financemanage.entity.SavingGoal;
import com.vn.financemanage.entity.SavingGoalContribution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface SavingGoalContributionRepository
        extends JpaRepository<SavingGoalContribution, Long> {

    List<SavingGoalContribution>
    findBySavingGoalOrderByContributionDateDescCreatedAtDesc(
            SavingGoal savingGoal);

    List<SavingGoalContribution>
    findBySavingGoalAndStatusOrderByContributionDateDesc(
            SavingGoal savingGoal, String status);

    @Query("""
        SELECT COALESCE(SUM(c.amount), 0)
        FROM SavingGoalContribution c
        WHERE c.savingGoal = :goal
          AND c.status = 'HELD'
    """)
    BigDecimal sumHeldAmountByGoal(@Param("goal") SavingGoal goal);
    // Kiểm tra ví có đang được sử dụng trong khoản đóng góp mục tiêu không
        boolean existsByWallet_Id(Long walletId);
}
