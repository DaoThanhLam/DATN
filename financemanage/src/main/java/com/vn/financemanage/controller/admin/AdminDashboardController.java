
package com.vn.financemanage.controller.admin;

import com.vn.financemanage.entity.User;
import com.vn.financemanage.repository.UserRepository;
import com.vn.financemanage.service.AdminUserService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminDashboardController {

    private final UserRepository userRepository;
    private final AdminUserService adminUserService;

    public AdminDashboardController(
            UserRepository userRepository,
            AdminUserService adminUserService) {
        this.userRepository = userRepository;
        this.adminUserService = adminUserService;
    }

    @GetMapping({"", "/"})
    public String dashboard(Principal principal, Model model) {

        // Thông tin admin đang đăng nhập
        User currentUser =
                adminUserService.getUserByEmail(principal.getName());

        model.addAttribute("user", currentUser);

        // Thống kê tài khoản
        long totalUsers = userRepository.count();
        long activeUsers = userRepository.countByStatus("ACTIVE");
        long inactiveUsers = userRepository.countByStatus("INACTIVE");
        long adminUsers = userRepository.countByRole("ADMIN");
        long normalUsers = userRepository.countByRole("USER");

        model.addAttribute("totalUsers", totalUsers);
        model.addAttribute("activeUsers", activeUsers);
        model.addAttribute("inactiveUsers", inactiveUsers);
        model.addAttribute("adminUsers", adminUsers);
        model.addAttribute("normalUsers", normalUsers);

        // 5 tài khoản đăng ký gần đây nhất
        List<User> recentUsers =
                userRepository.findTop5ByOrderByCreatedAtDesc();

        model.addAttribute("recentUsers", recentUsers);
        model.addAttribute("currentPage", "dashboard");

        return "admin/admin_dashboard";
    }
}
