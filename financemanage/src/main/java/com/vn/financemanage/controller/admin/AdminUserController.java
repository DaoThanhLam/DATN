
package com.vn.financemanage.controller.admin;

import com.vn.financemanage.entity.User;
import com.vn.financemanage.service.AdminUserService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;

@Controller
@RequestMapping("/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    // Danh sách tài khoản
    @GetMapping
    public String listUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            Principal principal,
            Model model) {

        model.addAttribute(
                "users",
                adminUserService.searchUsers(keyword, role, status)
        );

        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedRole", role);
        model.addAttribute("selectedStatus", status);
        model.addAttribute("currentPage", "users");

        User currentUser =
                adminUserService.getUserByEmail(principal.getName());

        model.addAttribute("user", currentUser);

        return "admin/admin_users";
    }

    // Xem chi tiết tài khoản
    @GetMapping("/{id}")
    public String userDetail(
            @PathVariable Long id,
            Principal principal,
            Model model,
            RedirectAttributes redirectAttributes) {

        try {
            model.addAttribute(
                    "account",
                    adminUserService.getUserById(id)
            );

            model.addAttribute(
                    "user",
                    adminUserService.getUserByEmail(principal.getName())
            );

            model.addAttribute("currentPage", "users");

            return "admin/admin_user_detail";

        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute(
                    "error", ex.getMessage()
            );

            return "redirect:/admin/users";
        }
    }

        // Tạo tài khoản
    @PostMapping("/create")
    public String createUser(
            @RequestParam String displayName,
            @RequestParam String email,
            @RequestParam String password,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) String phone,
            @RequestParam(defaultValue = "USER") String role,
            @RequestParam(defaultValue = "ACTIVE") String status,
            @RequestParam(value = "avatarFile", required = false)
            MultipartFile avatarFile,
            RedirectAttributes redirectAttributes) {

        try {
            adminUserService.createUser(
                    displayName,
                    email,
                    password,
                    gender,
                    phone,
                    role,
                    status,
                    avatarFile
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Tạo tài khoản thành công."
            );

        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    ex.getMessage()
            );
        }

        return "redirect:/admin/users";
    }


    // Cập nhật tài khoản
    @PostMapping("/{id}/update")
    public String updateUser(
            @PathVariable Long id,
            @RequestParam String displayName,
            @RequestParam String email,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) String phone,
            @RequestParam(defaultValue = "USER") String role,
            @RequestParam(defaultValue = "ACTIVE") String status,
            @RequestParam(value = "avatarFile", required = false)
                MultipartFile avatarFile,
            RedirectAttributes redirectAttributes) {

        try {
            adminUserService.updateUser(
                    id,
                    displayName,
                    email,
                    gender,
                    phone,
                    role,
                    status,
                    avatarFile
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Cập nhật tài khoản thành công."
            );

        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    ex.getMessage()
            );
        }

        return "redirect:/admin/users";
    }
    // Mở khóa tài khoản
    @PostMapping("/{id}/unlock")
    public String unlockUser(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        try {
            adminUserService.unlockUser(id);

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Đã mở khóa tài khoản thành công."
            );

        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    ex.getMessage()
            );
        }

        return "redirect:/admin/users";
    }
    // Khóa tài khoản
    @PostMapping("/{id}/lock")
    public String lockUser(
            @PathVariable Long id,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        try {
            adminUserService.lockUser(
                    id,
                    principal.getName()
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Đã khóa tài khoản thành công."
            );

        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    ex.getMessage()
            );
        }

        return "redirect:/admin/users";
    }

    @PostMapping("/{id}/delete")
    public String deleteUser(
            @PathVariable Long id,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        try {
            String result = adminUserService.deleteUser(
                    id,
                    principal.getName()
            );

            if ("DELETED".equals(result)) {
                redirectAttributes.addFlashAttribute(
                        "success",
                        "Đã xóa tài khoản thành công."
                );
            } else if ("DEACTIVATED".equals(result)) {
                redirectAttributes.addFlashAttribute(
                        "success",
                        "Tài khoản còn dữ liệu liên quan nên không thể xóa. "
                        + "Đã chuyển trạng thái sang INACTIVE."
                );
            }

        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    ex.getMessage()
            );
        }

        return "redirect:/admin/users";
    }

}
