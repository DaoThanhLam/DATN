
package com.vn.financemanage.repository;

import com.vn.financemanage.entity.Wallet;
import com.vn.financemanage.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WalletRepository extends JpaRepository<Wallet, Long> {

    // Lấy tất cả ví của một user
    List<Wallet> findByUserOrderByCreatedAtDesc(User user);

    // Tìm một ví thuộc user
    Optional<Wallet> findByIdAndUser(Long id, User user);

    // Kiểm tra user đã có ví chính hay chưa
    boolean existsByUserAndIsPrimaryTrue(User user);

    // Tìm ví chính của user
    Optional<Wallet> findByUserAndIsPrimaryTrue(User user);

    // Kiểm tra user có ví chính khác ngoài ví đang sửa hay không
    boolean existsByUserAndIsPrimaryTrueAndIdNot(User user, Long id);
}
