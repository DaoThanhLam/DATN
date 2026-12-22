
package com.vn.financemanage.controller.user;

import com.vn.financemanage.dto.RegisterRequest;
import com.vn.financemanage.service.UserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/login")
    public String login() {
        return "auth/login";
    }

    @GetMapping("/register")
    public String showRegisterForm(Model model) {

        model.addAttribute(
                "registerRequest",
                new RegisterRequest()
        );

        return "auth/register";
    }

    @PostMapping("/register")
    public String register(
            @Valid @ModelAttribute("registerRequest")
            RegisterRequest request,

            BindingResult bindingResult,

            Model model,
            RedirectAttributes redirectAttributes
    ) {

        if (bindingResult.hasErrors()) {
            return "auth/register";
        }

        String phone = request.getPhone();

        if (phone == null || !phone.matches("^[0-9]{10,11}$")) {
            model.addAttribute(
                    "error",
                    "Số điện thoại phải gồm 10 đến 11 chữ số, không được chứa chữ cái!"
            );
            return "auth/register";
        }

        try {

            userService.register(request);

            // Chuyển đến trang xác thực OTP
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Mã OTP đã được gửi đến email của bạn. Vui lòng kiểm tra email để xác thực tài khoản."
            );

            // Truyền email sang trang xác thực
            redirectAttributes.addAttribute(
                    "email",
                    request.getEmail()
            );

            return "redirect:/verify-register-otp";

        } catch (IllegalArgumentException e) {

            model.addAttribute("error", e.getMessage());

            return "auth/register";
        }
    }

    // Hiển thị trang nhập OTP đăng ký
    @GetMapping("/verify-register-otp")
    public String showVerifyRegistrationOtp(
            @RequestParam("email") String email,
            Model model
    ) {

        model.addAttribute("email", email);

        return "auth/verify_register_otp";
    }

    // Xác thực OTP đăng ký
    @PostMapping("/verify-register-otp")
    public String verifyRegistrationOtp(
            @RequestParam("email") String email,
            @RequestParam("otp") String otp,
            Model model,
            RedirectAttributes redirectAttributes
    ) {

        try {

            userService.verifyRegistrationOtp(email, otp);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Xác thực email thành công! Bạn có thể đăng nhập."
            );

            return "redirect:/login?registered=true";

        } catch (IllegalArgumentException e) {

            model.addAttribute("email", email);
            model.addAttribute("error", e.getMessage());

            return "auth/verify_register_otp";
        }
    }
}
