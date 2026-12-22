
package com.vn.financemanage.controller.user;

import com.vn.financemanage.dto.ChangePasswordRequest;
import com.vn.financemanage.dto.ConfirmChangePasswordRequest;
import com.vn.financemanage.service.ChangePasswordService;

import jakarta.validation.Valid;
import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ChangePasswordController {

    private final ChangePasswordService changePasswordService;

    public ChangePasswordController(
            ChangePasswordService changePasswordService) {
        this.changePasswordService = changePasswordService;
    }

    @GetMapping("/change-password")
    public String showPage(Model model) {
        model.addAttribute(
                "otpRequest", new ChangePasswordRequest());
        model.addAttribute(
                "confirmRequest", new ConfirmChangePasswordRequest());
        model.addAttribute("otpSent", false);

        return "user/change-password";
    }

    // Gửi OTP
    @PostMapping("/change-password/send-otp")
    public String sendOtp(
            Principal principal,
            @Valid @ModelAttribute("otpRequest")
            ChangePasswordRequest request,
            BindingResult result,
            Model model) {

        model.addAttribute(
                "confirmRequest", new ConfirmChangePasswordRequest());

        if (result.hasErrors()) {
            model.addAttribute("otpSent", false);
            return "user/change-password";
        }

        try {
            changePasswordService.sendChangePasswordOtp(
                    principal.getName(),
                    request.getCurrentPassword());

            model.addAttribute("otpSent", true);
            model.addAttribute(
                    "success",
                    "OTP đã được gửi đến email đăng ký của bạn.");

        } catch (IllegalArgumentException e) {
            model.addAttribute("otpSent", false);
            model.addAttribute("error", e.getMessage());
        } catch (Exception e) {
            model.addAttribute("otpSent", false);
            model.addAttribute(
                    "error",
                    "Không thể gửi OTP lúc này. Vui lòng thử lại sau.");
        }

        return "user/change-password";
    }

    // Xác minh OTP và đổi mật khẩu
    @PostMapping("/change-password/confirm")
    public String confirmOtp(
            Principal principal,
            @Valid @ModelAttribute("confirmRequest")
            ConfirmChangePasswordRequest request,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {

        model.addAttribute("otpRequest",
                new ChangePasswordRequest());
        model.addAttribute("otpSent", true);

        if (result.hasErrors()) {
            return "user/change-password";
        }

        try {
            changePasswordService.confirmChangePassword(
                    principal.getName(), request);

            redirectAttributes.addFlashAttribute(
                    "success", "Đổi mật khẩu thành công!");

            return "redirect:/settings";

        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            return "user/change-password";
        }
    }
}
