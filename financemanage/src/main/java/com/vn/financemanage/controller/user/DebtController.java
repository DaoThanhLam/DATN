package com.vn.financemanage.controller.user;

import com.vn.financemanage.entity.Debt;
import com.vn.financemanage.entity.DebtPayment;
import com.vn.financemanage.entity.User;
import com.vn.financemanage.entity.Wallet;
import com.vn.financemanage.repository.WalletRepository;
import com.vn.financemanage.service.DebtService;
import com.vn.financemanage.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.RoundingMode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/debts")
public class DebtController {

    private final DebtService debtService;
    private final UserService userService;
    private final WalletRepository walletRepository;


    public DebtController(
            DebtService debtService,
            UserService userService,
            WalletRepository walletRepository
    ) {
        this.debtService = debtService;
        this.userService = userService;
        this.walletRepository = walletRepository;
    }


    // =========================================================
    // GET /debts
    // DANH SÁCH KHOẢN NỢ
    // =========================================================

    @GetMapping
    public String debts(
            Authentication authentication,
            Model model
    ) {

        String email = authentication.getName();


        // =====================================================
        // DỮ LIỆU CHUNG
        // =====================================================

        addCommonData(
                email,
                model
        );


        // =====================================================
        // LẤY DANH SÁCH
        // =====================================================

        List<Debt> activeDebts =
                debtService.getActiveDebts(email);

        List<Debt> paidDebts =
                debtService.getPaidDebts(email);

        List<Debt> cancelledDebts =
                debtService.getCancelledDebts(email);


        model.addAttribute(
                "activeDebts",
                activeDebts
        );

        model.addAttribute(
                "paidDebts",
                paidDebts
        );

        model.addAttribute(
                "cancelledDebts",
                cancelledDebts
        );


        // =====================================================
        // TAB MẶC ĐỊNH
        // =====================================================

        model.addAttribute(
                "debtTab",
                "active"
        );


        // =====================================================
        // FORM DEBT RỖNG
        // =====================================================

        model.addAttribute(
                "debt",
                new Debt()
        );


        model.addAttribute(
                "modalMode",
                "none"
        );


        return "user/debt";
    }


    // =========================================================
    // GET /debts/create
    // MỞ FORM TẠO
    // =========================================================

    @GetMapping("/create")
    public String createForm(
            Authentication authentication,
            Model model
    ) {

        String email = authentication.getName();


        addCommonData(
                email,
                model
        );


        // Danh sách các khoản nợ hiện tại

        model.addAttribute(
                "activeDebts",
                debtService.getActiveDebts(email)
        );

        model.addAttribute(
                "paidDebts",
                debtService.getPaidDebts(email)
        );

        model.addAttribute(
                "cancelledDebts",
                debtService.getCancelledDebts(email)
        );


        // =====================================================
        // DEBT MỚI
        // =====================================================

        Debt debt = new Debt();

        debt.setDirection("BORROWED");

        debt.setOriginalAmount(
                null
        );

        debt.setStartDate(
                LocalDate.now()
        );

        debt.setStatus("ACTIVE");


        model.addAttribute(
                "debt",
                debt
        );


        model.addAttribute(
                "modalMode",
                "create"
        );

        model.addAttribute(
                "debtTab",
                "active"
        );


        return "user/debt";
    }


    // =========================================================
    // POST /debts/create
    // TẠO KHOẢN NỢ
    // =========================================================

    @PostMapping("/create")
    public String create(
            Authentication authentication,

            @RequestParam String direction,

            @RequestParam String personName,

            @RequestParam BigDecimal originalAmount,

            @RequestParam Long walletId,

            @RequestParam LocalDate startDate,

            @RequestParam(required = false) LocalDate deadline,

            @RequestParam(required = false) String description,

            Model model
    ) {

        String email = authentication.getName();


        try {

            debtService.createDebt(
                    email,
                    direction,
                    personName,
                    originalAmount,
                    walletId,
                    startDate,
                    deadline,
                    description
            );


            return "redirect:/debts";


        } catch (IllegalArgumentException e) {

            // =================================================
            // CÓ LỖI
            // MỞ LẠI MODAL CREATE
            // =================================================

            addCommonData(
                    email,
                    model
            );


            addDebtLists(
                    email,
                    model
            );


            Debt debt =
                    new Debt();


            debt.setDirection(direction);
            debt.setPersonName(personName);
            debt.setOriginalAmount(originalAmount);
            debt.setStartDate(startDate);
            debt.setDeadline(deadline);
            debt.setDescription(description);
            debt.setStatus("ACTIVE");


            // Lấy lại wallet đang chọn
            Wallet wallet =
                    findUserWallet(
                            email,
                            walletId
                    );


            if (wallet != null) {

                debt.setWallet(wallet);
            }


            model.addAttribute(
                    "debt",
                    debt
            );


            model.addAttribute(
                    "modalMode",
                    "create"
            );


            model.addAttribute(
                    "debtTab",
                    "active"
            );


            model.addAttribute(
                    "debtError",
                    e.getMessage()
            );


            return "user/debt";
        }
    }


    // =========================================================
    // GET /debts/edit/{id}
    // MỞ FORM SỬA
    // =========================================================

    @GetMapping("/edit/{id}")
    public String editForm(
            @PathVariable Long id,

            Authentication authentication,

            Model model
    ) {

        String email = authentication.getName();


        addCommonData(
                email,
                model
        );


        addDebtLists(
                email,
                model
        );


        // =====================================================
        // LẤY DEBT
        // =====================================================

        Debt debt =
                debtService.getDebt(
                        id,
                        email
                );


        model.addAttribute(
                "debt",
                debt
        );


        model.addAttribute(
                "modalMode",
                "edit"
        );


        model.addAttribute(
                "debtTab",
                "active"
        );


        return "user/debt";
    }


    // =========================================================
    // POST /debts/edit/{id}
    // CẬP NHẬT KHOẢN NỢ
    // =========================================================

    @PostMapping("/edit/{id}")
    public String edit(
            @PathVariable Long id,

            Authentication authentication,

            @RequestParam String direction,

            @RequestParam String personName,

            @RequestParam BigDecimal originalAmount,

            @RequestParam Long walletId,

            @RequestParam LocalDate startDate,

            @RequestParam(required = false) LocalDate deadline,

            @RequestParam(required = false) String description,

            Model model
    ) {

        String email = authentication.getName();


        try {

            debtService.updateDebt(
                    id,
                    email,
                    direction,
                    personName,
                    originalAmount,
                    walletId,
                    startDate,
                    deadline,
                    description
            );


            return "redirect:/debts";


        } catch (IllegalArgumentException e) {

            // =================================================
            // CÓ LỖI
            // MỞ LẠI MODAL EDIT
            // =================================================

            addCommonData(
                    email,
                    model
            );


            addDebtLists(
                    email,
                    model
            );


            Debt debt =
                    debtService.getDebt(
                            id,
                            email
                    );


            // =================================================
            // GIỮ DỮ LIỆU NGƯỜI DÙNG VỪA NHẬP
            // =================================================

            debt.setDirection(direction);
            debt.setPersonName(personName);
            debt.setOriginalAmount(originalAmount);
            debt.setStartDate(startDate);
            debt.setDeadline(deadline);
            debt.setDescription(description);


            Wallet wallet =
                    findUserWallet(
                            email,
                            walletId
                    );


            if (wallet != null
                    && debtService
                    .getPaidAmount(debt)
                    .compareTo(BigDecimal.ZERO) == 0) {

                debt.setWallet(wallet);
            }


            model.addAttribute(
                    "debt",
                    debt
            );


            model.addAttribute(
                    "modalMode",
                    "edit"
            );


            model.addAttribute(
                    "debtTab",
                    "active"
            );


            model.addAttribute(
                    "debtError",
                    e.getMessage()
            );


            return "user/debt";
        }
    }


    // =========================================================
    // GET /debts/{id}
    // CHI TIẾT KHOẢN NỢ
    // =========================================================

    @GetMapping("/{id}")
    public String detail(
            @PathVariable Long id,

            Authentication authentication,

            Model model
    ) {

        String email = authentication.getName();


        addCommonData(
                email,
                model
        );


        // =====================================================
        // LẤY DEBT
        // =====================================================

        Debt debt =
                debtService.getDebt(
                        id,
                        email
                );


        // =====================================================
        // LỊCH SỬ THANH TOÁN
        // =====================================================

        List<DebtPayment> payments =
                debtService.getPaymentHistory(
                        id,
                        email
                );


        // =====================================================
        // TÍNH THÔNG TIN
        // =====================================================

        BigDecimal paidAmount =
                debtService.getPaidAmount(
                        debt
                );


        BigDecimal remainingAmount =
                debtService.getRemainingAmount(
                        debt
                );


        boolean overdue =
                debtService.isOverdue(
                        debt
                );

        BigDecimal progressPercent = BigDecimal.ZERO;

        if (debt.getOriginalAmount() != null
                && debt.getOriginalAmount().compareTo(BigDecimal.ZERO) > 0) {

        progressPercent = paidAmount
                .multiply(BigDecimal.valueOf(100L))
                .divide(
                        debt.getOriginalAmount(),
                        2,
                        RoundingMode.HALF_UP
                );

        // Không để phần trăm vượt quá 100%
        if (progressPercent.compareTo(BigDecimal.valueOf(100L)) > 0) {
                progressPercent = BigDecimal.valueOf(100L);
        }
        }
        model.addAttribute(
                "progressPercent",
                progressPercent
        );

        model.addAttribute(
                "debt",
                debt
        );

        model.addAttribute(
                "payments",
                payments
        );

        model.addAttribute(
                "paidAmount",
                paidAmount
        );

        model.addAttribute(
                "remainingAmount",
                remainingAmount
        );

        model.addAttribute(
                "overdue",
                overdue
        );


        return "user/debt_detail";
    }


    // =========================================================
    // GET /debts/{id}/payment
    // MỞ FORM THANH TOÁN
    // =========================================================

    @GetMapping("/{id}/payment")
    public String paymentForm(
            @PathVariable Long id,

            Authentication authentication,

            Model model
    ) {

        String email = authentication.getName();


        addCommonData(
                email,
                model
        );


        addDebtLists(
                email,
                model
        );


        // =====================================================
        // DEBT
        // =====================================================

        Debt debt =
                debtService.getDebt(
                        id,
                        email
                );


        // =====================================================
        // PAYMENT RỖNG
        // =====================================================

        DebtPayment payment =
                new DebtPayment();


        payment.setDebt(debt);

        payment.setPaymentDate(
                LocalDate.now()
        );

        payment.setAmount(
                BigDecimal.ZERO
        );


        model.addAttribute(
                "debt",
                debt
        );


        model.addAttribute(
                "debtPayment",
                payment
        );


        model.addAttribute(
                "paidAmount",
                debtService.getPaidAmount(debt)
        );


        model.addAttribute(
                "remainingAmount",
                debtService.getRemainingAmount(debt)
        );


        model.addAttribute(
                "modalMode",
                "payment"
        );


        model.addAttribute(
                "debtTab",
                "active"
        );


        return "user/debt";
    }


    // =========================================================
    // POST /debts/{id}/payment
    // THÊM LẦN THANH TOÁN
    // =========================================================

    @PostMapping("/{id}/payment")
    public String payment(
            @PathVariable Long id,

            Authentication authentication,

            @RequestParam Long walletId,

            @RequestParam BigDecimal amount,

            @RequestParam LocalDate paymentDate,

            @RequestParam(required = false) String note,

            Model model
    ) {

        String email = authentication.getName();


        try {

            debtService.createPayment(
                    email,
                    id,
                    walletId,
                    amount,
                    paymentDate,
                    note
            );


            return "redirect:/debts/" + id;


        } catch (IllegalArgumentException e) {

            // =================================================
            // CÓ LỖI
            // MỞ LẠI PAYMENT MODAL
            // =================================================

            addCommonData(
                    email,
                    model
            );


            addDebtLists(
                    email,
                    model
            );


            Debt debt =
                    debtService.getDebt(
                            id,
                            email
                    );


            DebtPayment payment =
                    new DebtPayment();


            payment.setDebt(debt);
            payment.setAmount(amount);
            payment.setPaymentDate(paymentDate);
            payment.setNote(note);


            Wallet wallet =
                    findUserWallet(
                            email,
                            walletId
                    );


            if (wallet != null) {

                payment.setWallet(wallet);
            }


            model.addAttribute(
                    "debt",
                    debt
            );


            model.addAttribute(
                    "debtPayment",
                    payment
            );


            model.addAttribute(
                    "paidAmount",
                    debtService.getPaidAmount(debt)
            );


            model.addAttribute(
                    "remainingAmount",
                    debtService.getRemainingAmount(debt)
            );


            model.addAttribute(
                    "modalMode",
                    "payment"
            );


            model.addAttribute(
                    "debtTab",
                    "active"
            );


            model.addAttribute(
                    "debtPaymentError",
                    e.getMessage()
            );


            return "user/debt";
        }
    }


    // =========================================================
    // POST /debts/{id}/payments/{paymentId}/delete
    // XÓA MỘT LẦN THANH TOÁN
    // =========================================================

    @PostMapping("/{id}/payments/{paymentId}/delete")
    public String deletePayment(
            @PathVariable Long id,

            @PathVariable Long paymentId,

            Authentication authentication
    ) {

        debtService.deletePayment(
                authentication.getName(),
                id,
                paymentId
        );


        return "redirect:/debts/" + id;
    }


    // =========================================================
    // POST /debts/{id}/cancel
    // HỦY KHOẢN NỢ
    // =========================================================
        @PostMapping("/{id}/cancel")
        public String cancel(
                @PathVariable Long id,
                Authentication authentication,
                RedirectAttributes redirectAttributes
        ) {

        try {

                debtService.cancelDebt(
                        id,
                        authentication.getName()
                );

                redirectAttributes.addFlashAttribute(
                        "successMessage",
                        "Hủy khoản nợ thành công!"
                );

        } catch (IllegalArgumentException e) {

                String errorMessage = e.getMessage();

                if ("Số dư ví không đủ để thực hiện giao dịch".equals(errorMessage)) {
                errorMessage = "Không thể hủy khoản nợ vì số dư ví không đủ để hoàn tác. Vui lòng kiểm tra lại số dư ví.";
                }

                redirectAttributes.addFlashAttribute(
                        "errorMessage",
                        errorMessage
                );
        }

        return "redirect:/debts";
        }
    // =========================================================
// POST /debts/{id}/delete
// XÓA VĨNH VIỄN KHOẢN NỢ ĐÃ HỦY
// =========================================================

        @PostMapping("/{id}/delete")
        public String deleteCancelledDebt(
                @PathVariable Long id,
                Authentication authentication
        ) {

        debtService.deleteCancelledDebt(
                id,
                authentication.getName()
        );

        return "redirect:/debts";
        }


    // =========================================================
    // COMMON DATA
    // =========================================================

    private void addCommonData(
            String email,
            Model model
    ) {

        // =====================================================
        // USER
        // =====================================================

        User user =
                userService.findByEmail(email);


        if (user == null) {

            throw new IllegalArgumentException(
                    "Không tìm thấy tài khoản"
            );
        }


        model.addAttribute(
                "user",
                user
        );


        // =====================================================
        // NAVBAR
        // =====================================================

        model.addAttribute(
                "currentPage",
                "debts"
        );


        // =====================================================
        // WALLETS
        //
        // Chỉ lấy wallet của user hiện tại.
        // =====================================================

        List<Wallet> wallets =
                walletRepository
                        .findAll()
                        .stream()
                        .filter(wallet ->
                                wallet.getUser() != null
                                && wallet.getUser().getId() != null
                                && wallet.getUser()
                                        .getId()
                                        .equals(user.getId())
                        )
                        .toList();


        model.addAttribute(
                "wallets",
                wallets
        );
    }


    // =========================================================
    // THÊM DANH SÁCH DEBT
    // =========================================================

    private void addDebtLists(
            String email,
            Model model
    ) {

        model.addAttribute(
                "activeDebts",
                debtService.getActiveDebts(email)
        );


        model.addAttribute(
                "paidDebts",
                debtService.getPaidDebts(email)
        );


        model.addAttribute(
                "cancelledDebts",
                debtService.getCancelledDebts(email)
        );
    }


    // =========================================================
    // TÌM WALLET CỦA USER
    // =========================================================

    private Wallet findUserWallet(
            String email,
            Long walletId
    ) {

        if (walletId == null) {
            return null;
        }


        User user =
                userService.findByEmail(email);


        if (user == null) {
            return null;
        }


        return walletRepository
                .findById(walletId)
                .filter(wallet ->
                        wallet.getUser() != null
                        && wallet.getUser().getId() != null
                        && wallet.getUser()
                                .getId()
                                .equals(user.getId())
                )
                .orElse(null);
    }
}