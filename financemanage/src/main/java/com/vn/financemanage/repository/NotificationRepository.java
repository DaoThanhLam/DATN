
package com.vn.financemanage.repository;

import com.vn.financemanage.entity.Notification;
import com.vn.financemanage.entity.NotificationReferenceType;
import com.vn.financemanage.entity.NotificationType;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    // =========================================================
    // LẤY TẤT CẢ THÔNG BÁO CỦA NGƯỜI DÙNG
    // Mới nhất hiển thị trước
    // =========================================================

    Page<Notification> findByUser_IdOrderByCreatedAtDesc(
            Long userId,
            Pageable pageable
    );


    // =========================================================
    // LẤY THÔNG BÁO CHƯA ĐỌC
    // =========================================================

    Page<Notification> findByUser_IdAndIsReadFalseOrderByCreatedAtDesc(
            Long userId,
            Pageable pageable
    );
    List<Notification> findTop5ByUser_IdOrderByCreatedAtDesc(Long userId);

    // =========================================================
    // LẤY THÔNG BÁO ĐÃ ĐỌC
    // =========================================================

    Page<Notification> findByUser_IdAndIsReadTrueOrderByCreatedAtDesc(
            Long userId,
            Pageable pageable
    );


    // =========================================================
    // ĐẾM SỐ THÔNG BÁO CHƯA ĐỌC
    // =========================================================

    long countByUser_IdAndIsReadFalse(Long userId);


    // =========================================================
    // TÌM THÔNG BÁO THEO ID VÀ NGƯỜI SỞ HỮU
    // =========================================================

    Optional<Notification> findByIdAndUser_Id(
            Long id,
            Long userId
    );
     // Kiểm tra thông báo đã tồn tại để tránh tạo trùng
    boolean existsByUser_IdAndTypeAndReferenceId(
            Long userId,
            NotificationType type,
            Long referenceId
    );
    boolean existsByUser_IdAndTypeAndReferenceIdAndReferenceType(
        Long userId,
        NotificationType type,
        Long referenceId,
        NotificationReferenceType referenceType
      );


    // =========================================================
    // ĐÁNH DẤU TẤT CẢ THÔNG BÁO LÀ ĐÃ ĐỌC
    // =========================================================

    @Modifying(
            clearAutomatically = true,
            flushAutomatically = true
    )
    @Query("""
        UPDATE Notification n
        SET n.isRead = true
        WHERE n.user.id = :userId
        AND n.isRead = false
    """)
    int markAllAsReadByUserId(
            @Param("userId") Long userId
    );
    @Modifying(clearAutomatically = true, flushAutomatically = true)
        @Query("""
        DELETE FROM Notification n
        WHERE n.user.id = :userId
        AND n.isRead = true
        """)
        int deleteAllReadByUserId(@Param("userId") Long userId);
}
