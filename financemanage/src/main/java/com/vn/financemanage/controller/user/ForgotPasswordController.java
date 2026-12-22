package com.vn.financemanage.controller.user;

import com.vn.financemanage.service.PasswordResetService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ForgotPasswordController {

    private final PasswordResetService passwordResetService;

    public ForgotPasswordController(
            PasswordResetService passwordResetService
    ) {
        this.passwordResetService = passwordResetService;
    }

    @GetMapping("/forgot-password")
    public String forgotPasswordPage() {
        return "auth/forgot-password";
    }

    @PostMapping("/forgot-password")
    public String sendOtp(
            @RequestParam("email") String email,
            RedirectAttributes redirectAttributes
    ) {
        if (email == null || email.trim().isEmpty()) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Vui lòng nhập email."
            );
            return "redirect:/forgot-password";
        }

        try {
            passwordResetService.sendOtp(email);

            // Không tiết lộ email có tài khoản hay không.
            redirectAttributes.addFlashAttribute(
                    "message",
                    "Nếu email đã đăng ký và đang hoạt động, "
                    + "bạn sẽ nhận được mã OTP. "
                    + "Vui lòng kiểm tra hộp thư và thư rác."
            );

            redirectAttributes.addFlashAttribute(
                    "email",
                    email.trim()
            );

            return "redirect:/reset-password";

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Không thể gửi email lúc này. "
                    + "Vui lòng kiểm tra cấu hình Gmail và thử lại."
            );
            return "redirect:/forgot-password";
        }
    }

    @GetMapping("/reset-password")
    public String resetPasswordPage() {
        return "auth/reset-password";
    }

    @PostMapping("/reset-password")
    public String resetPassword(
            @RequestParam("email") String email,
            @RequestParam("otp") String otp,
            @RequestParam("newPassword") String newPassword,
            @RequestParam("confirmPassword") String confirmPassword,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        model.addAttribute("email", email);

        if (otp == null || !otp.matches("\\d{6}")) {
            model.addAttribute(
                    "error",
                    "OTP phải gồm đúng 6 chữ số."
            );
            return "auth/reset-password";
        }

        if (newPassword == null
                || newPassword.length() < 6
                || newPassword.length() > 100) {
            model.addAttribute(
                    "error",
                    "Mật khẩu phải có từ 6 đến 100 ký tự."
            );
            return "auth/reset-password";
        }

        if (!newPassword.equals(confirmPassword)) {
            model.addAttribute(
                    "error",
                    "Mật khẩu xác nhận không khớp."
            );
            return "auth/reset-password";
        }

        try {
            passwordResetService.resetPassword(
                    email,
                    otp,
                    newPassword
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Đặt lại mật khẩu thành công. "
                    + "Vui lòng đăng nhập bằng mật khẩu mới."
            );

            return "redirect:/login";

        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            return "auth/reset-password";

        } catch (Exception e) {
            model.addAttribute(
                    "error",
                    "Có lỗi xảy ra. Vui lòng thử lại."
            );
            return "auth/reset-password";
        }
    }
}