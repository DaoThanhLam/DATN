
package com.vn.financemanage.controller.user;

import com.vn.financemanage.dto.ChangeEmailRequest;
import com.vn.financemanage.dto.UpdateProfileRequest;
import com.vn.financemanage.dto.VerifyEmailOtpRequest;
import com.vn.financemanage.entity.User;
import com.vn.financemanage.repository.UserRepository;
import com.vn.financemanage.service.EmailVerificationService;
import com.vn.financemanage.service.UserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import java.security.Principal;
import java.util.Optional;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class SettingsController {

    private final UserRepository userRepository;
    private final UserService userService;
    private final EmailVerificationService emailVerificationService;

    public SettingsController(
            UserRepository userRepository,
            UserService userService,
            EmailVerificationService emailVerificationService) {

        this.userRepository = userRepository;
        this.userService = userService;
        this.emailVerificationService = emailVerificationService;
    }

    // =========================
    // HIỂN THỊ TRANG CÀI ĐẶT
    // =========================

    @GetMapping("/settings")
    public String showSettings(Principal principal, Model model) {

        if (principal == null) {
            return "redirect:/login";
        }

        Optional<User> userOptional =
                userRepository.findByEmail(principal.getName());

        if (userOptional.isEmpty()) {
            return "redirect:/login?error=true";
        }

        User user = userOptional.get();

        addSettingsModel(user, model);

        return "user/settings";
    }

    // =========================
    // CẬP NHẬT THÔNG TIN CÁ NHÂN
    // =========================

    @PostMapping("/settings")
    public String updateSettings(
            Principal principal,

            @Valid @ModelAttribute("profileRequest")
            UpdateProfileRequest request,

            BindingResult bindingResult,

            @RequestParam(value = "avatarFile", required = false)
            MultipartFile avatarFile,

            Model model,
            RedirectAttributes redirectAttributes) {

        if (principal == null) {
            return "redirect:/login";
        }

        String currentEmail = principal.getName();

        if (bindingResult.hasErrors()) {

            Optional<User> userOptional =
                    userRepository.findByEmail(currentEmail);

            if (userOptional.isEmpty()) {
                return "redirect:/login?error=true";
            }

            addSettingsModel(userOptional.get(), model);

            return "user/settings";
        }

        try {

            userService.updateProfile(
                    currentEmail,
                    request,
                    avatarFile
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Cập nhật thông tin tài khoản thành công!"
            );

            return "redirect:/settings";

        } catch (IllegalArgumentException e) {

            Optional<User> userOptional =
                    userRepository.findByEmail(currentEmail);

            if (userOptional.isEmpty()) {
                return "redirect:/login?error=true";
            }

            model.addAttribute("error", e.getMessage());

            addSettingsModel(userOptional.get(), model);

            return "user/settings";
        }
    }

    // =========================
    // YÊU CẦU ĐỔI EMAIL - GỬI OTP
    // =========================

    @PostMapping("/settings/email/request-otp")
    public String requestEmailChange(
            Principal principal,

            @Valid @ModelAttribute("changeEmailRequest")
            ChangeEmailRequest request,

            BindingResult bindingResult,

            Model model,
            RedirectAttributes redirectAttributes) {

        if (principal == null) {
            return "redirect:/login";
        }

        String currentEmail = principal.getName();

        if (bindingResult.hasErrors()) {

            Optional<User> userOptional =
                    userRepository.findByEmail(currentEmail);

            if (userOptional.isEmpty()) {
                return "redirect:/login?error=true";
            }

            addSettingsModel(userOptional.get(), model);

            return "user/settings";
        }

        try {

            emailVerificationService.requestEmailChange(
                    currentEmail,
                    request
            );

            redirectAttributes.addFlashAttribute(
                    "emailOtpSuccess",
                    "Mã OTP đã được gửi đến email mới của bạn. Vui lòng kiểm tra hộp thư."
            );

            return "redirect:/settings";

        } catch (IllegalArgumentException e) {

            Optional<User> userOptional =
                    userRepository.findByEmail(currentEmail);

            if (userOptional.isEmpty()) {
                return "redirect:/login?error=true";
            }

            model.addAttribute("emailOtpError", e.getMessage());

            addSettingsModel(userOptional.get(), model);

            return "user/settings";
        }
    }

    // =========================
    // XÁC NHẬN OTP ĐỔI EMAIL
    // =========================

    @PostMapping("/settings/email/verify-otp")
    public String verifyEmailChange(
            Principal principal,

            @Valid @ModelAttribute("verifyEmailOtpRequest")
            VerifyEmailOtpRequest request,

            BindingResult bindingResult,

            Model model,
            RedirectAttributes redirectAttributes,
            HttpServletRequest httpRequest) {

        if (principal == null) {
            return "redirect:/login";
        }

        String currentEmail = principal.getName();

        if (bindingResult.hasErrors()) {

            Optional<User> userOptional =
                    userRepository.findByEmail(currentEmail);

            if (userOptional.isEmpty()) {
                return "redirect:/login?error=true";
            }

            addSettingsModel(userOptional.get(), model);

            return "user/settings";
        }

        try {

            emailVerificationService.verifyEmailChangeOtp(
                    currentEmail,
                    request
            );

            // Email đã thay đổi, yêu cầu đăng nhập lại
            // bằng email mới để tránh giữ principal cũ.

            if (httpRequest.getSession(false) != null) {
                httpRequest.getSession(false).invalidate();
            }

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Đổi email thành công! Vui lòng đăng nhập bằng email mới."
            );

            return "redirect:/login?emailChanged=true";

        } catch (IllegalArgumentException e) {

            Optional<User> userOptional =
                    userRepository.findByEmail(currentEmail);

            if (userOptional.isEmpty()) {
                return "redirect:/login?error=true";
            }

            model.addAttribute("emailOtpError", e.getMessage());

            addSettingsModel(userOptional.get(), model);

            return "user/settings";
        }
    }

    // =========================
    // GỬI LẠI OTP ĐỔI EMAIL
    // =========================

    @PostMapping("/settings/email/resend-otp")
    public String resendEmailChangeOtp(
            Principal principal,
            RedirectAttributes redirectAttributes) {

        if (principal == null) {
            return "redirect:/login";
        }

        String currentEmail = principal.getName();

        try {

            emailVerificationService.resendEmailChangeOtp(
                    currentEmail
            );

            redirectAttributes.addFlashAttribute(
                    "emailOtpSuccess",
                    "Mã OTP mới đã được gửi đến email của bạn."
            );

        } catch (IllegalArgumentException e) {

            redirectAttributes.addFlashAttribute(
                    "emailOtpError",
                    e.getMessage()
            );
        }

        return "redirect:/settings";
    }

    // =========================
    // HÀM DÙNG CHUNG ĐỂ ĐƯA DỮ LIỆU LÊN VIEW
    // =========================

    private void addSettingsModel(User user, Model model) {

        UpdateProfileRequest profileRequest =
                new UpdateProfileRequest();

        profileRequest.setDisplayName(user.getDisplayName());
        profileRequest.setGender(user.getGender());
        profileRequest.setPhone(user.getPhone());

        model.addAttribute("profileRequest", profileRequest);

        model.addAttribute("changeEmailRequest", new ChangeEmailRequest());

        model.addAttribute("verifyEmailOtpRequest", new VerifyEmailOtpRequest());

        model.addAttribute("user", user);

        model.addAttribute("activeMenu", "settings");
    }
}
