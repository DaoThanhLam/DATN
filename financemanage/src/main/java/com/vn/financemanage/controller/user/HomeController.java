package com.vn.financemanage.controller.user;

import com.vn.financemanage.entity.User;
import com.vn.financemanage.service.UserService;
import com.vn.financemanage.service.WalletService;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.math.BigDecimal;

@Controller
public class HomeController {

    private final UserService userService;
    private final WalletService walletService;

      public HomeController(
            UserService userService,
            WalletService walletService
    ) {
        this.userService = userService;
        this.walletService = walletService;
    }
    @GetMapping("/")
    public String home(
            Model model,
            Authentication authentication
    ) {

        // Lấy email của tài khoản đang đăng nhập
        String email = authentication.getName();

        // Tìm user trong database
        User user = userService.findByEmail(email);

        var wallets = walletService.getUserWallets(user);

        // Tính tổng số dư
        BigDecimal totalBalance = wallets.stream()
                .map(wallet -> wallet.getBalance())
                .reduce(
                        BigDecimal.ZERO,
                        BigDecimal::add
                );

        // Truyền user sang index.html
        model.addAttribute("user", user);

        model.addAttribute("wallets", wallets);

        model.addAttribute(
                "totalBalance",
                totalBalance
        );

        model.addAttribute("currentPage", "home");

        return "index";
    }
}