package com.vn.financemanage.controller.user;

import com.vn.financemanage.entity.User;
import com.vn.financemanage.entity.Wallet;
import com.vn.financemanage.service.UserService;
import com.vn.financemanage.service.WalletService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

@Controller
@RequestMapping("/wallets")
public class WalletController {

    private final WalletService walletService;
    private final UserService userService;

    public WalletController(
            WalletService walletService,
            UserService userService
    ) {
        this.walletService = walletService;
        this.userService = userService;
    }


    // =====================================================
    // GET /wallets/create
    // MỞ FORM THÊM VÍ
    // =====================================================

    @GetMapping("/create")
    public String createForm(
            Authentication authentication,
            Model model
    ) {

        User user = getCurrentUser(authentication);

        addHomeData(user, model);

        Wallet wallet = new Wallet();

        wallet.setBalance(BigDecimal.ZERO);

        model.addAttribute(
                "hasPrimaryWallet",
                walletService.hasPrimaryWallet(user)
        );

        model.addAttribute(
                "wallet",
                wallet
        );

        model.addAttribute(
                "modalMode",
                "create"
        );

        return "index";
    }


    // =====================================================
    // POST /wallets/create
    // LƯU VÍ
    // =====================================================

    @PostMapping("/create")
    public String create(
            @RequestParam String name,
            @RequestParam String type,
            @RequestParam(required = false) BigDecimal balance,
            @RequestParam(required = false) String description,
            @RequestParam(required = false, defaultValue = "false")
                boolean isPrimary,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {

        User user = getCurrentUser(authentication);

        walletService.createWallet(
                user,
                name,
                type,
                balance,
                description,
                isPrimary
        );
         redirectAttributes.addFlashAttribute(
                "successMessage",
                "Thêm ví thành công!"
        );

        return "redirect:/";
    }


    // =====================================================
    // GET /wallets/edit/{id}
    // MỞ FORM SỬA
    // =====================================================

    @GetMapping("/edit/{id}")
    public String editForm(
            @PathVariable Long id,
            Authentication authentication,
            Model model
    ) {

        User user = getCurrentUser(authentication);

        addHomeData(user, model);

        Wallet wallet =
                walletService.getWallet(id, user);
        model.addAttribute(
                "hasOtherPrimaryWallet",
                walletService.hasOtherPrimaryWallet(user, id)
        );

        model.addAttribute(
                "wallet",
                wallet
        );

        model.addAttribute(
                "modalMode",
                "edit"
        );

        return "index";
    }


    // =====================================================
    // POST /wallets/edit/{id}
    // CẬP NHẬT
    // =====================================================

    @PostMapping("/edit/{id}")
    public String update(
            @PathVariable Long id,
            @RequestParam String name,
            @RequestParam String type,
            @RequestParam(required = false) BigDecimal balance,
            @RequestParam(required = false) String description,
            @RequestParam(required = false, defaultValue = "false")
                boolean isPrimary,
            Authentication authentication
    ) {

        User user = getCurrentUser(authentication);

        walletService.updateWallet(
                id,
                user,
                name,
                type,
                balance,
                description,
                isPrimary
        );

        return "redirect:/";
    }


    // =====================================================
    // POST /wallets/delete/{id}
    // XÓA
    // =====================================================

   @PostMapping("/delete/{id}")
        public String delete(
                @PathVariable Long id,
                Authentication authentication,
                RedirectAttributes redirectAttributes
        ) {
        User user = getCurrentUser(authentication);

        try {
                walletService.deleteWallet(id, user);

                redirectAttributes.addFlashAttribute(
                        "successMessage",
                        "Xóa ví thành công!"
                );

        } catch (IllegalArgumentException e) {

                redirectAttributes.addFlashAttribute(
                        "errorMessage",
                        e.getMessage()
                );
        }

        return "redirect:/";
        }


    // =====================================================
    // DỮ LIỆU CHUNG
    // =====================================================

    private void addHomeData(
            User user,
            Model model
    ) {

        model.addAttribute(
                "user",
                user
        );

        model.addAttribute(
                "currentPage",
                "home"
        );

        model.addAttribute(
                "wallets",
                walletService.getUserWallets(user)
        );

        model.addAttribute(
                "totalBalance",
                walletService.getTotalBalance(user)
        );
    }


    // =====================================================
    // USER HIỆN TẠI
    // =====================================================

    private User getCurrentUser(
            Authentication authentication
    ) {

        return userService.findByEmail(
                authentication.getName()
        );
    }
}