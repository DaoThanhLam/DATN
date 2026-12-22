
package com.vn.financemanage.repository;

import com.vn.financemanage.entity.SavingGoal;
import com.vn.financemanage.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SavingGoalRepository
        extends JpaRepository<SavingGoal, Long> {

    List<SavingGoal> findByUserOrderByCreatedAtDesc(User user);

    List<SavingGoal> findByUserAndStatusOrderByCreatedAtDesc(
            User user, String status);

    Optional<SavingGoal> findByIdAndUser(Long id, User user);
}
