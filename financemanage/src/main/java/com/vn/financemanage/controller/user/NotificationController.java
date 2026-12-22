package com.vn.financemanage.controller.user;

import com.vn.financemanage.entity.Notification;
import com.vn.financemanage.service.NotificationService;
import com.vn.financemanage.entity.User;
import com.vn.financemanage.repository.UserRepository;
import org.springframework.security.core.Authentication;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    private final UserRepository userRepository;

    // Constructor Injection
    public NotificationController(
            NotificationService notificationService,
             UserRepository userRepository
    ) {
        this.notificationService = notificationService;
        this.userRepository = userRepository;
    }

    // LẤY TẤT CẢ THÔNG BÁO
    @GetMapping("/{userId}")
    public ResponseEntity<Page<Notification>> getAll(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {

        Pageable pageable = PageRequest.of(page, size);

        return ResponseEntity.ok(
                notificationService.getAllNotifications(
                        userId, pageable));
    }

    // LẤY THÔNG BÁO CHƯA ĐỌC
    @GetMapping("/{userId}/unread")
    public ResponseEntity<Page<Notification>> getUnread(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {

        return ResponseEntity.ok(
                notificationService.getUnreadNotifications(
                        userId, PageRequest.of(page, size)));
    }

    // LẤY THÔNG BÁO ĐÃ ĐỌC
    @GetMapping("/{userId}/read")
    public ResponseEntity<Page<Notification>> getRead(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {

        return ResponseEntity.ok(
                notificationService.getReadNotifications(
                        userId, PageRequest.of(page, size)));
    }

    // ĐẾM THÔNG BÁO CHƯA ĐỌC
    @GetMapping("/{userId}/unread-count")
    public ResponseEntity<Map<String, Long>> unreadCount(
            @PathVariable Long userId
    ) {

        return ResponseEntity.ok(
                Map.of(
                        "unreadCount",
                        notificationService.countUnread(userId)
                ));
    }

    // ĐÁNH DẤU MỘT THÔNG BÁO ĐÃ ĐỌC
    @PutMapping("/{userId}/{notificationId}/read")
    public ResponseEntity<?> markAsRead(
            @PathVariable Long userId,
            @PathVariable Long notificationId
    ) {

        boolean success = notificationService.markAsRead(
                notificationId, userId);

        if (!success) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(
                Map.of("message", "Đã đánh dấu thông báo là đã đọc"));
    }

    // ĐÁNH DẤU TẤT CẢ ĐÃ ĐỌC
    @PutMapping("/{userId}/read-all")
    public ResponseEntity<?> markAllAsRead(
            @PathVariable Long userId
    ) {

        int count = notificationService.markAllAsRead(userId);

        return ResponseEntity.ok(
                Map.of(
                        "message", "Đã đọc tất cả thông báo",
                        "updatedCount", count
                ));
    }

    // XÓA MỘT THÔNG BÁO ĐÃ ĐỌC CỦA TÀI KHOẢN ĐANG ĐĂNG NHẬP
        @DeleteMapping("/{notificationId}")
        public ResponseEntity<?> deleteCurrentUserNotification(
                @PathVariable Long notificationId,
                Authentication authentication
        ) {

                if (authentication == null
                        || !authentication.isAuthenticated()
                        || "anonymousUser".equals(authentication.getName())) {

                        return ResponseEntity.status(401).build();
                }

                User user = userRepository.findByEmail(authentication.getName())
                        .orElse(null);

                if (user == null) {
                        return ResponseEntity.status(401).build();
                }

                boolean success = notificationService.deleteNotification(
                        notificationId,
                        user.getId()
                );

                if (!success) {
                        return ResponseEntity.notFound().build();
                }

                return ResponseEntity.ok(
                        Map.of("message", "Xóa thông báo thành công")
                );
        }
        // XÓA TẤT CẢ THÔNG BÁO ĐÃ ĐỌC CỦA TÀI KHOẢN ĐANG ĐĂNG NHẬP
        @DeleteMapping("/read")
        public ResponseEntity<?> deleteAllReadNotifications(
                Authentication authentication
        ) {

                if (authentication == null
                        || !authentication.isAuthenticated()
                        || "anonymousUser".equals(authentication.getName())) {

                        return ResponseEntity.status(401).build();
                }

                User user = userRepository.findByEmail(authentication.getName())
                        .orElse(null);

                if (user == null) {
                        return ResponseEntity.status(401).build();
                }

                int deletedCount = notificationService.deleteAllReadNotifications(
                        user.getId()
                );

                return ResponseEntity.ok(
                        Map.of(
                                "message", "Đã xóa tất cả thông báo đã đọc",
                                "deletedCount", deletedCount
                        )
                );
        }
    // ĐÁNH DẤU THÔNG BÁO CỦA TÀI KHOẢN ĐANG ĐĂNG NHẬP
        @PutMapping("/{notificationId}/read")
        public ResponseEntity<?> markCurrentUserNotificationAsRead(
                @PathVariable Long notificationId,
                Authentication authentication
        ) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {

                return ResponseEntity.status(401).build();
        }

        User user = userRepository.findByEmail(authentication.getName())
                .orElse(null);

        if (user == null) {
                return ResponseEntity.status(401).build();
        }

        boolean success = notificationService.markAsRead(
                notificationId,
                user.getId()
        );

        if (!success) {
                return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(
                Map.of("message", "Đã đánh dấu thông báo là đã đọc")
        );
        }
}
