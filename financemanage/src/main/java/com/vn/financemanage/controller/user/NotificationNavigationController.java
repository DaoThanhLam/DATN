
package com.vn.financemanage.controller.user;

import com.vn.financemanage.service.NotificationService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/notifications")
public class NotificationNavigationController {

    private final NotificationService notificationService;

    public NotificationNavigationController(
            NotificationService notificationService
    ) {
        this.notificationService = notificationService;
    }

    @GetMapping("/{id}/open")
    public String openNotification(
            @PathVariable Long id,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {

        try {

            if (authentication == null
                    || !authentication.isAuthenticated()
                    || "anonymousUser".equals(authentication.getName())) {

                return "redirect:/login";
            }

            String redirectUrl =
                    notificationService.getNotificationRedirectUrl(
                            id,
                            authentication.getName()
                    );

            return "redirect:" + redirectUrl;

        } catch (IllegalArgumentException e) {

            redirectAttributes.addFlashAttribute(
                    "notificationError",
                    e.getMessage()
            );

            return "redirect:/";
        }
    }
}
