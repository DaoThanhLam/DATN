package com.vn.financemanage.controller.user;

import com.vn.financemanage.dto.BudgetCard;
import com.vn.financemanage.entity.Budget;
import com.vn.financemanage.entity.User;
import com.vn.financemanage.service.BudgetService;
import com.vn.financemanage.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import com.vn.financemanage.entity.Category;
import java.math.BigDecimal;
import java.time.LocalDate;

@Controller
@RequestMapping("/budgets")
public class BudgetController {

    private final BudgetService budgetService;
    private final UserService userService;


    public BudgetController(
            BudgetService budgetService,
            UserService userService
    ) {
        this.budgetService = budgetService;
        this.userService = userService;
    }


    // =========================================================
    // GET /budgets
    // DANH SÁCH NGÂN SÁCH
    // =========================================================

    @GetMapping
    public String budgets(
            Authentication authentication,
            Model model
    ) {

        String email = authentication.getName();

        addCommonData(
                email,
                model
        );

        model.addAttribute(
                "budgetCards",
                budgetService.getBudgetCards(email)
        );

        model.addAttribute(
                "budget",
                new Budget()
        );

        model.addAttribute(
                "modalMode",
                "none"
        );

        return "user/budget";
    }


    // =========================================================
    // GET /budgets/create
    // MỞ FORM THÊM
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

        model.addAttribute(
                "budgetCards",
                budgetService.getBudgetCards(email)
        );


        Budget budget = new Budget();

        budget.setStartDate(
                LocalDate.now()
        );

        budget.setEndDate(
                LocalDate.now()
        );

        budget.setAmount(
                BigDecimal.ZERO
        );


        model.addAttribute(
                "budget",
                budget
        );

        model.addAttribute(
                "modalMode",
                "create"
        );

        return "user/budget";
    }


    // =========================================================
    // POST /budgets/create
    // LƯU
    // =========================================================

    @PostMapping("/create")
    public String create(
            Authentication authentication,
            @RequestParam Long categoryId,
            @RequestParam BigDecimal amount,
            @RequestParam LocalDate startDate,
            @RequestParam LocalDate endDate,
            Model model
    ) {

        String email = authentication.getName();


        try {

            budgetService.createBudget(
                    email,
                    categoryId,
                    amount,
                    startDate,
                    endDate
            );

            return "redirect:/budgets";

        } catch (IllegalArgumentException e) {

            // =================================================
            // CÓ LỖI -> MỞ LẠI MODAL CREATE
            // =================================================

            addCommonData(
                    email,
                    model
            );

            model.addAttribute(
                    "budgetCards",
                    budgetService.getBudgetCards(email)
            );


            Budget budget = new Budget();

            budget.setAmount(amount);
            budget.setStartDate(startDate);
            budget.setEndDate(endDate);
            budget.setCategory(
                        findSelectedCategory(categoryId)
                );


            // Giữ category mà user vừa chọn
            model.addAttribute(
                    "budget",
                    budget
            );


            model.addAttribute(
                    "modalMode",
                    "create"
            );


            model.addAttribute(
                    "budgetError",
                    e.getMessage()
            );


            return "user/budget";
        }
    }


    // =========================================================
    // GET /budgets/edit/{id}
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

        model.addAttribute(
                "budgetCards",
                budgetService.getBudgetCards(email)
        );


        Budget budget =
                budgetService.getBudget(
                        id,
                        email
                );


        model.addAttribute(
                "budget",
                budget
        );

        model.addAttribute(
                "modalMode",
                "edit"
        );

        return "user/budget";
    }


    // =========================================================
    // POST /budgets/edit/{id}
    // CẬP NHẬT
    // =========================================================

    @PostMapping("/edit/{id}")
    public String edit(
            @PathVariable Long id,
            Authentication authentication,
            @RequestParam Long categoryId,
            @RequestParam BigDecimal amount,
            @RequestParam LocalDate startDate,
            @RequestParam LocalDate endDate,
            Model model
    ) {

        String email = authentication.getName();


        try {

            budgetService.updateBudget(
                    id,
                    email,
                    categoryId,
                    amount,
                    startDate,
                    endDate
            );

            return "redirect:/budgets";

        } catch (IllegalArgumentException e) {

            // =================================================
            // CÓ LỖI -> MỞ LẠI MODAL EDIT
            // =================================================

            addCommonData(
                    email,
                    model
            );

            model.addAttribute(
                    "budgetCards",
                    budgetService.getBudgetCards(email)
            );


            // Lấy lại budget cũ để giữ id/user/category
            Budget budget =
                    budgetService.getBudget(
                            id,
                            email
                    );


            // Ghi đè dữ liệu user vừa nhập
            budget.setAmount(amount);
            budget.setStartDate(startDate);
            budget.setEndDate(endDate);
            budget.setCategory(
                        findSelectedCategory(categoryId)
                );

            // categoryId thì controller chưa thể tự tạo Category mới,
            // nên vẫn giữ category hiện tại nếu lỗi.
            // Form sẽ hiển thị lại dữ liệu gần nhất.


            model.addAttribute(
                    "budget",
                    budget
            );


            model.addAttribute(
                    "modalMode",
                    "edit"
            );


            model.addAttribute(
                    "budgetError",
                    e.getMessage()
            );


            return "user/budget";
        }
    }
    // =========================================================
        // GET /budgets/detail/{id}
        // CHI TIẾT NGÂN SÁCH
        // =========================================================

        @GetMapping("/detail/{id}")
        public String budgetDetail(
                @PathVariable Long id,
                Authentication authentication,
                Model model
        ) {

        String email = authentication.getName();

        addCommonData(email, model);

        BudgetCard budgetCard = budgetService
                .getBudgetCards(email)
                .stream()
                .filter(card -> card.getId().equals(id))
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy ngân sách"
                        )
                );

        model.addAttribute("budgetCard", budgetCard);
         // Danh sách giao dịch thuộc đúng ngân sách
        model.addAttribute(
                "budgetTransactions",
                budgetService.getTransactionsByBudget(id, email)
        );

        return "user/budget_detail";
        }


    // =========================================================
    // POST /budgets/delete/{id}
    // XÓA
    // =========================================================

    @PostMapping("/delete/{id}")
    public String delete(
            @PathVariable Long id,
            Authentication authentication
    ) {

        budgetService.deleteBudget(
                id,
                authentication.getName()
        );

        return "redirect:/budgets";
    }


    // =========================================================
    // COMMON DATA
    // =========================================================

    private void addCommonData(
            String email,
            Model model
    ) {

        // USER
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


        // NAVBAR
        model.addAttribute(
                "currentPage",
                "budget"
        );


        // CHỈ CATEGORY:
        // EXPENSE + ACTIVE
        model.addAttribute(
                "categories",
                budgetService.getActiveExpenseCategories()
        );
    }
    // =========================================================
        // TÌM DANH MỤC ĐƯỢC CHỌN
        // =========================================================

        private Category findSelectedCategory(Long categoryId) {

        if (categoryId == null) {
                return null;
        }

        return budgetService.getActiveExpenseCategories()
                .stream()
                .filter(category -> category.getId().equals(categoryId))
                .findFirst()
                .orElse(null);
        }
}