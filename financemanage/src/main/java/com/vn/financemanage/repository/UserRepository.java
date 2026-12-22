package com.vn.financemanage.repository;

import com.vn.financemanage.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

     @Query("""
        SELECT u FROM User u
        WHERE (
            :keyword IS NULL
            OR LOWER(u.displayName) LIKE LOWER(CONCAT('%', :keyword, '%'))
            OR LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%'))
            OR LOWER(COALESCE(u.phone, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
        )
        AND (:role IS NULL OR u.role = :role)
        AND (:status IS NULL OR u.status = :status)
        ORDER BY u.createdAt DESC
    """)
    List<User> searchUsers(
            @Param("keyword") String keyword,
            @Param("role") String role,
            @Param("status") String status
    );
    long countByStatus(String status);

    long countByRole(String role);

    long countByRoleAndStatus(String role, String status);

    List<User> findTop5ByOrderByCreatedAtDesc();
}