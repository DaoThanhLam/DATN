package com.vn.financemanage.controller.user;

import com.vn.financemanage.entity.Category;
import com.vn.financemanage.entity.Transaction;
import com.vn.financemanage.entity.User;
import com.vn.financemanage.entity.Wallet;
import com.vn.financemanage.service.TransactionService;
import com.vn.financemanage.service.UserService;


import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;

@Controller
@RequestMapping("/transactions")
public class TransactionController {

    private final TransactionService transactionService;
    private final UserService userService;


    public TransactionController(
            TransactionService transactionService,
            UserService userService
    ) {
        this.transactionService =
                transactionService;

        this.userService =
                userService;
    }


    // =========================================================
    // GET /transactions
    // =========================================================

        @GetMapping
        public String transactions(
                Authentication authentication,
                Model model,
               @RequestParam(required = false)
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                LocalDate startDate,

                @RequestParam(required = false)
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                LocalDate endDate
        ) {
        String email = authentication.getName();

        addCommonData(email, model);

        // Kiểm tra khoảng ngày
        if (startDate != null && endDate != null
                && startDate.isAfter(endDate)) {

                model.addAttribute(
                        "filterError",
                        "Từ ngày không được lớn hơn đến ngày."
                );

                // Giữ danh sách giao dịch để trang vẫn hiển thị bình thường
                model.addAttribute(
                        "transactions",
                        transactionService.getTransactions(email)
                );
        } else {
                model.addAttribute(
                        "transactions",
                        transactionService.getTransactionsByDateRange(
                                email,
                                startDate,
                                endDate
                        )
                );
        }

        // Giữ lại ngày đã chọn trên giao diện
        model.addAttribute("startDate", startDate);
        model.addAttribute("endDate", endDate);

        model.addAttribute("transaction", new Transaction());
        model.addAttribute("modalMode", "none");

        return "user/transaction";
        }



    // =========================================================
    // GET /transactions/create
    // =========================================================

    @GetMapping("/create")
    public String createForm(
            Authentication authentication,
            Model model
    ) {

        String email =
                authentication.getName();


        addCommonData(
                email,
                model
        );


        model.addAttribute(
                "transactions",
                transactionService
                        .getTransactions(email)
        );


        Transaction transaction =
                new Transaction();


        transaction.setTransactionDate(
                LocalDate.now()
        );


        transaction.setTransactionSubtype(
                "NORMAL"
        );


        model.addAttribute(
                "transaction",
                transaction
        );


        model.addAttribute(
                "modalMode",
                "create"
        );


        return "user/transaction";
    }


    // =========================================================
    // POST /transactions/create
    // =========================================================

    @PostMapping("/create")
    public String create(
            Authentication authentication,

            Model model,

            @RequestParam Long walletId,

           @RequestParam(required = false) Long categoryId,

            @RequestParam String type,

            @RequestParam(
                    defaultValue = "NORMAL"
            )
            String transactionSubtype,

            @RequestParam(
                    required = false
            )
            Long relatedTransactionId,

            @RequestParam BigDecimal amount,

            @RequestParam(
                    required = false
            )
            String description,

            @RequestParam LocalDate transactionDate
    ) {

        String email =
                authentication.getName();


        String error = null;

        try {
                error = transactionService.createTransaction(
                        email,
                        walletId,
                        categoryId,
                        type,
                        transactionSubtype,
                        relatedTransactionId,
                        amount,
                        description,
                        transactionDate
                );

                } catch (IllegalArgumentException e) {
                error = e.getMessage();
                }


        // =====================================================
        // REFUND VƯỢT SỐ TIỀN CHO PHÉP
        // =====================================================

        if (error != null) {

            addCommonData(
                    email,
                    model
            );


            model.addAttribute(
                    "transactions",
                    transactionService
                            .getTransactions(email)
            );


            Transaction transaction =
                        buildTransactionForForm(
                                null,
                                walletId,
                                categoryId,
                                type,
                                transactionSubtype,
                                relatedTransactionId,
                                amount,
                                description,
                                transactionDate,
                                email
                        );


            model.addAttribute(
                    "transaction",
                    transaction
            );


            model.addAttribute(
                    "transactionError",
                    error
            );


            model.addAttribute(
                    "modalMode",
                    "create"
            );


            return "user/transaction";
        }


        return "redirect:/transactions";
    }


    // =========================================================
    // GET /transactions/edit/{id}
    // =========================================================

    @GetMapping("/edit/{id}")
    public String editForm(
            @PathVariable Long id,

            Authentication authentication,

            Model model
    ) {

        String email =
                authentication.getName();


        addCommonData(
                email,
                model
        );


        model.addAttribute(
                "transactions",
                transactionService
                        .getTransactions(email)
        );


        Transaction transaction =
                transactionService.getTransaction(
                        id,
                        email
                );


        model.addAttribute(
                "transaction",
                transaction
        );


        model.addAttribute(
                "modalMode",
                "edit"
        );


        return "user/transaction";
    }


    // =========================================================
    // POST /transactions/edit/{id}
    // =========================================================

    @PostMapping("/edit/{id}")
    public String edit(
            @PathVariable Long id,

            Authentication authentication,

            Model model,

            @RequestParam Long walletId,

            @RequestParam(required = false) Long categoryId,

            @RequestParam String type,

            @RequestParam(
                    defaultValue = "NORMAL"
            )
            String transactionSubtype,

            @RequestParam(
                    required = false
            )
            Long relatedTransactionId,

            @RequestParam BigDecimal amount,

            @RequestParam(
                    required = false
            )
            String description,

            @RequestParam LocalDate transactionDate
    ) {

        String email =
                authentication.getName();


        String error = null;

        try {
        error = transactionService.updateTransaction(
                id,
                email,
                walletId,
                categoryId,
                type,
                transactionSubtype,
                relatedTransactionId,
                amount,
                description,
                transactionDate
        );

        } catch (IllegalArgumentException e) {
        error = e.getMessage();
        }


        // =====================================================
        // REFUND VƯỢT SỐ TIỀN CHO PHÉP
        // =====================================================

        if (error != null) {

            addCommonData(
                    email,
                    model
            );


            model.addAttribute(
                    "transactions",
                    transactionService
                            .getTransactions(email)
            );


            Transaction transaction =
                    buildTransactionForForm(
                            id,
                            walletId,
                            categoryId,
                            type,
                            transactionSubtype,
                            relatedTransactionId,
                            amount,
                            description,
                            transactionDate,
                            email
                    );


            model.addAttribute(
                    "transaction",
                    transaction
            );


            model.addAttribute(
                    "transactionError",
                    error
            );


            model.addAttribute(
                    "modalMode",
                    "edit"
            );


            return "user/transaction";
        }


        return "redirect:/transactions";
    }

    @GetMapping("/detail/{id}")
        public String transactionDetail(
                @PathVariable Long id,
                Authentication authentication,
                Model model
        ) {
        String email = authentication.getName();

        addCommonData(email, model);

        Transaction transaction =
                transactionService.getTransaction(id, email);

        model.addAttribute("transaction", transaction);

        return "user/transaction_detail";
        }


    // =========================================================
    // DELETE
    // =========================================================

   @PostMapping("/delete/{id}")
        public String delete(
                @PathVariable Long id,

                Authentication authentication,

                RedirectAttributes redirectAttributes
        ) {

        try {

                transactionService.deleteTransaction(
                        id,
                        authentication.getName()
                );

                redirectAttributes.addFlashAttribute(
                        "successMessage",
                        "Xóa giao dịch thành công!"
                );

        } catch (IllegalArgumentException e) {

                redirectAttributes.addFlashAttribute(
                        "transactionError",
                        e.getMessage()
                );
        }

        return "redirect:/transactions";
        }


    // =========================================================
    // BUILD TRANSACTION FOR FORM
    // =========================================================
    //
    // Dùng khi create/update bị lỗi REFUND.
    //
    // Mục đích:
    // giữ lại toàn bộ dữ liệu người dùng vừa nhập
    // để form không bị reset.
    // =========================================================

    private Transaction buildTransactionForForm(
            Long transactionId,
            Long walletId,
            Long categoryId,
            String type,
            String transactionSubtype,
            Long relatedTransactionId,
            BigDecimal amount,
            String description,
            LocalDate transactionDate,
            String email
    ) {

        Transaction transaction =
                new Transaction();


        // =====================================================
        // ID
        // =====================================================

        transaction.setId(
                transactionId
        );


        // =====================================================
        // BASIC
        // =====================================================

        transaction.setType(
                type
        );

        transaction.setTransactionSubtype(
                transactionSubtype
        );

        transaction.setAmount(
                amount
        );

        transaction.setDescription(
                description
        );

        transaction.setTransactionDate(
                transactionDate
        );


        // =====================================================
        // WALLET
        // =====================================================
        //
        // Chỉ cần ID để Thymeleaf selected đúng.
        // =====================================================

        if (walletId != null) {

            Wallet wallet =
                    new Wallet();


            wallet.setId(
                    walletId
            );


            transaction.setWallet(
                    wallet
            );
        }


        // =====================================================
        // REFUND
        //
        // Category phải lấy từ khoản chi gốc.
        // =====================================================

        if ("REFUND".equals(
                transactionSubtype
        )
                && relatedTransactionId != null) {

            Transaction relatedTransaction =
                    transactionService.getTransaction(
                            relatedTransactionId,
                            email
                    );


            transaction.setRelatedTransaction(
                    relatedTransaction
            );


            transaction.setCategory(
                    relatedTransaction.getCategory()
            );

            return transaction;
        }


        // =====================================================
        // NORMAL
        //
        // Chỉ cần ID để selected đúng.
        // =====================================================

        if (categoryId != null) {

            Category category =
                    new Category();


            category.setId(
                    categoryId
            );


            transaction.setCategory(
                    category
            );
        }


        return transaction;
    }


    // =========================================================
    // COMMON DATA
    // =========================================================

    private void addCommonData(
            String email,
            Model model
    ) {

        User user =
                userService.findByEmail(email);


        if (user == null) {

            throw new IllegalArgumentException(
                    "Không tìm thấy tài khoản"
            );
        }


        // USER

        model.addAttribute(
                "user",
                user
        );


        // NAVBAR

        model.addAttribute(
                "currentPage",
                "transactions"
        );


        // WALLETS

        model.addAttribute(
                "wallets",
                transactionService
                        .getWallets(email)
        );


        // EXPENSE CATEGORIES

        model.addAttribute(
                "expenseCategories",
                transactionService
                        .getActiveCategories(
                                "EXPENSE"
                        )
        );


        // INCOME CATEGORIES

        model.addAttribute(
                "incomeCategories",
                transactionService
                        .getActiveCategories(
                                "INCOME"
                        )
        );


        // KHOẢN CHI CÓ THỂ REFUND

        model.addAttribute(
                "refundSourceTransactions",
                transactionService
                        .getExpenseTransactionsForRefund(
                                email
                        )
        );
    }
}