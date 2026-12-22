package com.vn.financemanage.service;

import com.vn.financemanage.entity.*;
import com.vn.financemanage.repository.BudgetRepository;
import com.vn.financemanage.repository.DebtRepository;
import com.vn.financemanage.repository.NotificationRepository;
import com.vn.financemanage.repository.SavingGoalRepository;
import com.vn.financemanage.repository.UserRepository;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final BudgetRepository budgetRepository;
    private final DebtRepository debtRepository;
    private final SavingGoalRepository savingGoalRepository;

    // Constructor Injection
    public NotificationService(
        NotificationRepository notificationRepository,
        UserRepository userRepository,
        BudgetRepository budgetRepository,
        DebtRepository debtRepository,
        SavingGoalRepository savingGoalRepository
    ) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.budgetRepository = budgetRepository;
        this.debtRepository = debtRepository;
        this.savingGoalRepository = savingGoalRepository;
    }

    // TẠO THÔNG BÁO
    @Transactional
    public Notification createNotification(
            Long userId,
            String title,
            String message,
            NotificationType type,
            Long referenceId,
            NotificationReferenceType referenceType
    ) {

        if (referenceId != null &&
        notificationRepository
                .existsByUser_IdAndTypeAndReferenceIdAndReferenceType(
                        userId,
                        type,
                        referenceId,
                        referenceType
                )) {
            return null;
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new RuntimeException("Không tìm thấy người dùng"));

        Notification notification = new Notification();

        notification.setUser(user);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setType(type);
        notification.setReferenceId(referenceId);
        notification.setReferenceType(referenceType);
        notification.setRead(false);

        return notificationRepository.save(notification);
    }

    // LẤY TẤT CẢ THÔNG BÁO
    public Page<Notification> getAllNotifications(
            Long userId, Pageable pageable) {

        return notificationRepository
                .findByUser_IdOrderByCreatedAtDesc(userId, pageable);
    }

    // LẤY THÔNG BÁO CHƯA ĐỌC
    public Page<Notification> getUnreadNotifications(
            Long userId, Pageable pageable) {

        return notificationRepository
                .findByUser_IdAndIsReadFalseOrderByCreatedAtDesc(
                        userId, pageable);
    }

    // LẤY THÔNG BÁO ĐÃ ĐỌC
    public Page<Notification> getReadNotifications(
            Long userId, Pageable pageable) {

        return notificationRepository
                .findByUser_IdAndIsReadTrueOrderByCreatedAtDesc(
                        userId, pageable);
    }

    // ĐẾM THÔNG BÁO CHƯA ĐỌC
    public long countUnread(Long userId) {

        return notificationRepository
                .countByUser_IdAndIsReadFalse(userId);
    }

    // ĐÁNH DẤU MỘT THÔNG BÁO ĐÃ ĐỌC
    @Transactional
    public boolean markAsRead(Long notificationId, Long userId) {

        Optional<Notification> optional =
                notificationRepository.findByIdAndUser_Id(
                        notificationId, userId);

        if (optional.isEmpty()) {
            return false;
        }

        Notification notification = optional.get();
        notification.setRead(true);

        notificationRepository.save(notification);

        return true;
    }

    // ĐÁNH DẤU TẤT CẢ ĐÃ ĐỌC
    @Transactional
    public int markAllAsRead(Long userId) {

        return notificationRepository.markAllAsReadByUserId(userId);
    }

    // XÓA MỘT THÔNG BÁO ĐÃ ĐỌC
        @Transactional
        public boolean deleteNotification(
                Long notificationId, Long userId) {

        Optional<Notification> optional =
                notificationRepository.findByIdAndUser_Id(
                        notificationId, userId);

        if (optional.isEmpty()) {
                return false;
        }

        Notification notification = optional.get();

        // Không cho phép xóa thông báo chưa đọc
        if (!notification.isRead()) {
                return false;
        }

        notificationRepository.delete(notification);

        return true;
        }
        // XÓA TẤT CẢ THÔNG BÁO ĐÃ ĐỌC
        @Transactional
        public int deleteAllReadNotifications(Long userId) {

        return notificationRepository.deleteAllReadByUserId(userId);
        }
    // LẤY 5 THÔNG BÁO MỚI NHẤT
        @Transactional(readOnly = true)
        public List<Notification> getRecentNotifications(Long userId) {

        return notificationRepository
                .findTop5ByUser_IdOrderByCreatedAtDesc(userId);
        }

        @Transactional
        public String getNotificationRedirectUrl(
                Long notificationId,
                String email
        ) {

        // Lấy người dùng đang đăng nhập
        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy người dùng."
                        )
                );

        // Chỉ lấy thông báo thuộc người dùng hiện tại
        Notification notification =
                notificationRepository.findByIdAndUser_Id(
                        notificationId,
                        user.getId()
                ).orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy thông báo."
                        )
                );

        Long referenceId = notification.getReferenceId();

        NotificationReferenceType referenceType =
                notification.getReferenceType();

        if (referenceId == null || referenceType == null) {
                throw new IllegalArgumentException(
                        "Thông báo không có đối tượng liên quan."
                );
        }

        String redirectUrl;

        switch (referenceType) {

                case BUDGET:

                budgetRepository.findByIdAndUser(referenceId, user)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Không tìm thấy ngân sách."
                                )
                        );

                redirectUrl = "/budgets/detail/" + referenceId;
                break;

                case DEBT:

                debtRepository.findByIdAndUser(referenceId, user)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Không tìm thấy khoản nợ."
                                )
                        );

                redirectUrl = "/debts/" + referenceId;
                break;

                case SAVING_GOAL:

                savingGoalRepository.findByIdAndUser(referenceId, user)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Không tìm thấy mục tiêu tiết kiệm."
                                )
                        );

                redirectUrl = "/saving-goals/" + referenceId;
                break;

                default:
                throw new IllegalArgumentException(
                        "Loại thông báo không hợp lệ."
                );
        }

        // Đánh dấu thông báo đã đọc
        notification.setRead(true);
        notificationRepository.save(notification);

        return redirectUrl;
        }
}
