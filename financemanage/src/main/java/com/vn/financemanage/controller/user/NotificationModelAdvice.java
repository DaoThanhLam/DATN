package com.vn.financemanage.controller.user;

import com.vn.financemanage.entity.User;
import com.vn.financemanage.repository.UserRepository;
import com.vn.financemanage.repository.AdminAnnouncementRepository;
import com.vn.financemanage.service.NotificationService;

import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.Collections;

@ControllerAdvice
public class NotificationModelAdvice {

    private final NotificationService notificationService;
    private final UserRepository userRepository;
    private final AdminAnnouncementRepository adminAnnouncementRepository;

    public NotificationModelAdvice(
            NotificationService notificationService,
            UserRepository userRepository,
            AdminAnnouncementRepository adminAnnouncementRepository) {

        this.notificationService = notificationService;
        this.userRepository = userRepository;
        this.adminAnnouncementRepository = adminAnnouncementRepository;
    }

    @ModelAttribute
    public void addNotificationData(
            Model model,
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {

            model.addAttribute("unreadCount", 0);
            model.addAttribute("recentNotifications", Collections.emptyList());
            model.addAttribute("recentAdminAnnouncements", Collections.emptyList());
            return;
        }

        User user = userRepository.findByEmail(authentication.getName())
                .orElse(null);

        if (user == null) {
            model.addAttribute("unreadCount", 0);
            model.addAttribute("recentNotifications", Collections.emptyList());
            model.addAttribute("recentAdminAnnouncements", Collections.emptyList());
            return;
        }

        // Thông báo cá nhân: giao dịch, ngân sách, mục tiêu, khoản nợ...
        model.addAttribute(
                "unreadCount",
                notificationService.countUnread(user.getId())
        );

        model.addAttribute(
                "recentNotifications",
                notificationService.getRecentNotifications(user.getId())
        );

        // Thông báo chung do Admin tạo
        model.addAttribute(
                "recentAdminAnnouncements",
                adminAnnouncementRepository.findTop5ByOrderByCreatedAtDesc()
        );
    }
}