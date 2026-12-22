package com.vn.financemanage.controller.user;

import com.vn.financemanage.entity.SavingGoal;
import com.vn.financemanage.entity.SavingGoalContribution;
import com.vn.financemanage.entity.User;

import com.vn.financemanage.service.SavingGoalService;
import com.vn.financemanage.service.UserService;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/saving-goals")
public class SavingGoalController {

    private final SavingGoalService savingGoalService;
    private final UserService userService;

    public SavingGoalController(
            SavingGoalService savingGoalService,
            UserService userService
    ) {
        this.savingGoalService = savingGoalService;
        this.userService = userService;
    }

    // =========================================================
    // 1. DANH SÁCH MỤC TIÊU
    // GET /saving-goals
    // =========================================================

    @GetMapping
    public String goals(
            Authentication authentication,
            Model model
    ) {
        String email = authentication.getName();

        addListData(email, model);

        model.addAttribute("goal", newGoalForm());
        model.addAttribute("modalMode", "none");

        return "user/saving_goal";
    }

    // =========================================================
    // 2. MỞ MODAL TẠO MỤC TIÊU
    // GET /saving-goals/create
    // =========================================================

    @GetMapping("/create")
    public String createForm(
            Authentication authentication,
            Model model
    ) {
        String email = authentication.getName();

        addListData(email, model);

        model.addAttribute("goal", newGoalForm());
        model.addAttribute("modalMode", "create");

        return "user/saving_goal";
    }

    // =========================================================
    // 3. TẠO MỤC TIÊU
    // POST /saving-goals/create
    // =========================================================

    @PostMapping("/create")
    public String create(
            Authentication authentication,

            @RequestParam String name,
            @RequestParam String goalType,
            @RequestParam BigDecimal targetAmount,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate deadline,

            @RequestParam String frequency,

            @RequestParam(required = false)
            String description,

            Model model,
            RedirectAttributes redirectAttributes
    ) {
        String email = authentication.getName();

        try {
            savingGoalService.createGoal(
                    email,
                    name,
                    goalType,
                    targetAmount,
                    startDate,
                    deadline,
                    frequency,
                    description
            );

            redirectAttributes.addFlashAttribute(
                    "goalSuccess",
                    "Tạo mục tiêu thành công."
            );

            return "redirect:/saving-goals";

        } catch (IllegalArgumentException e) {

            addListData(email, model);

            SavingGoal goal = newGoalForm();

            goal.setName(name);
            goal.setGoalType(goalType);
            goal.setTargetAmount(targetAmount);
            goal.setStartDate(startDate);
            goal.setDeadline(deadline);
            goal.setFrequency(frequency);
            goal.setDescription(description);

            model.addAttribute("goal", goal);
            model.addAttribute("modalMode", "create");
            model.addAttribute("goalError", e.getMessage());

            return "user/saving_goal";
        }
    }

    // =========================================================
    // 4. MỞ MODAL SỬA MỤC TIÊU
    // GET /saving-goals/edit/{id}
    // =========================================================

    @GetMapping("/edit/{id}")
    public String editForm(
            @PathVariable Long id,
            Authentication authentication,
            Model model
    ) {
        String email = authentication.getName();

        addListData(email, model);

        SavingGoal goal = savingGoalService.getGoal(id, email);

        model.addAttribute("goal", goal);
        model.addAttribute("modalMode", "edit");

        return "user/saving_goal";
    }

    // =========================================================
        // 5. CẬP NHẬT TOÀN BỘ THÔNG TIN MỤC TIÊU
        // POST /saving-goals/edit/{id}
        // =========================================================

        @PostMapping("/edit/{id}")
        public String edit(
                @PathVariable Long id,
                Authentication authentication,

                @RequestParam String name,
                @RequestParam String goalType,
                @RequestParam BigDecimal targetAmount,

                @RequestParam
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                LocalDate startDate,

                @RequestParam
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                LocalDate deadline,

                @RequestParam String frequency,

                @RequestParam(required = false)
                String description,

                Model model,
                RedirectAttributes redirectAttributes
        ) {
        String email = authentication.getName();

        try {
                savingGoalService.updateGoalDetails(
                        id,
                        email,
                        name,
                        goalType,
                        targetAmount,
                        startDate,
                        deadline,
                        frequency,
                        description
                );

                redirectAttributes.addFlashAttribute(
                        "goalSuccess",
                        "Cập nhật mục tiêu thành công."
                );

                return "redirect:/saving-goals";

        } catch (IllegalArgumentException e) {

                // Lỗi do dữ liệu không hợp lệ.
                return showEditError(
                        id, email, name, goalType, targetAmount,
                        startDate, deadline, frequency, description,
                        e.getMessage(), model
                );

        } catch (DataIntegrityViolationException e) {

                // Lỗi do ràng buộc dữ liệu trong database.
                return showEditError(
                        id, email, name, goalType, targetAmount,
                        startDate, deadline, frequency, description,
                        "Không thể cập nhật mục tiêu do vi phạm "
                        + "quy tắc dữ liệu. Vui lòng kiểm tra ngày "
                        + "hoàn thành và thử lại.",
                        model
                );
        }
        }

        // =========================================================
        // HIỂN THỊ LỖI TRÊN MODAL SỬA MỤC TIÊU
        // =========================================================

        private String showEditError(
                Long id,
                String email,
                String name,
                String goalType,
                BigDecimal targetAmount,
                LocalDate startDate,
                LocalDate deadline,
                String frequency,
                String description,
                String errorMessage,
                Model model
        ) {
        // Nạp lại dữ liệu cho trang danh sách.
        addListData(email, model);

        // Lấy lại mục tiêu của người dùng hiện tại.
        SavingGoal goal = savingGoalService.getGoal(id, email);

        // Giữ lại tất cả dữ liệu đã nhập.
        goal.setName(name);
        goal.setGoalType(goalType);
        goal.setTargetAmount(targetAmount);
        goal.setStartDate(startDate);
        goal.setDeadline(deadline);
        goal.setFrequency(frequency);
        goal.setDescription(description);

        model.addAttribute("goal", goal);
        model.addAttribute("modalMode", "edit");
        model.addAttribute("goalError", errorMessage);

        return "user/saving_goal";
        }

    // =========================================================
    // 6. CHI TIẾT MỤC TIÊU
    // GET /saving-goals/{id}
    // =========================================================

    @GetMapping("/{id}")
    public String detail(
            @PathVariable Long id,
            Authentication authentication,
            Model model
    ) {
        String email = authentication.getName();

        addCommonData(email, model);

        SavingGoal goal = savingGoalService.getGoal(id, email);

        List<SavingGoalContribution> contributions =
                savingGoalService.getContributionHistory(id, email);

        BigDecimal currentAmount =
                savingGoalService.getDisplayCurrentAmount(id, email);

        BigDecimal remainingAmount =
                savingGoalService.getRemainingAmount(id, email);

        BigDecimal progressPercent =
                savingGoalService.getProgressPercent(id, email);

        model.addAttribute("goal", goal);
        model.addAttribute("contributions", contributions);

        model.addAttribute("currentAmount", currentAmount);
        model.addAttribute("remainingAmount", remainingAmount);
        model.addAttribute("progressPercent", progressPercent);

        return "user/saving_goal_detail";
    }

    // =========================================================
    // 7. MỞ MODAL GÓP TIỀN TRÊN TRANG DANH SÁCH
    // GET /saving-goals/{id}/contribute
    // =========================================================

    @GetMapping("/{id}/contribute")
    public String contributeForm(
            @PathVariable Long id,
            Authentication authentication,
            Model model
    ) {
        String email = authentication.getName();

        // Nạp các dữ liệu mà saving_goal.html cần.
        addListData(email, model);

        // Lấy mục tiêu thuộc tài khoản đang đăng nhập.
        SavingGoal goal = savingGoalService.getGoal(id, email);

        model.addAttribute("goal", goal);

        // Điều kiện để saving_goal_modal.html hiện form góp tiền.
        model.addAttribute("modalMode", "contribute");

        // Dữ liệu mặc định của form.
        model.addAttribute("contributionDate", LocalDate.now());
        model.addAttribute("walletId", null);
        model.addAttribute("amount", null);
        model.addAttribute("note", "");

        model.addAttribute(
                "currentAmount",
                savingGoalService.getCurrentAmount(id, email)
        );

        model.addAttribute(
                "remainingAmount",
                savingGoalService.getRemainingAmount(id, email)
        );

        return "user/saving_goal";
    }

    // =========================================================
    // 8. XỬ LÝ GÓP TIỀN
    // POST /saving-goals/{id}/contribute
    // =========================================================

    @PostMapping("/{id}/contribute")
    public String contribute(
            @PathVariable Long id,
            Authentication authentication,

            @RequestParam Long walletId,
            @RequestParam BigDecimal amount,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate contributionDate,

            @RequestParam(required = false)
            String note,

            Model model,
            RedirectAttributes redirectAttributes
    ) {
        String email = authentication.getName();

        try {
            savingGoalService.contribute(
                    email,
                    id,
                    walletId,
                    amount,
                    contributionDate,
                    note
            );

            redirectAttributes.addFlashAttribute(
                    "goalSuccess",
                    "Góp tiền vào mục tiêu thành công."
            );

            // Quay lại danh sách để xem tiến độ mới nhất.
            return "redirect:/saving-goals";

        } catch (IllegalArgumentException e) {

            // Tải lại danh sách nếu giao dịch không hợp lệ.
            addListData(email, model);

            // Lấy lại mục tiêu của người dùng.
            SavingGoal goal = savingGoalService.getGoal(id, email);

            model.addAttribute("goal", goal);
            model.addAttribute("modalMode", "contribute");
            model.addAttribute("goalError", e.getMessage());

            // Giữ nguyên dữ liệu form đã nhập.
            model.addAttribute("walletId", walletId);
            model.addAttribute("amount", amount);
            model.addAttribute("contributionDate", contributionDate);
            model.addAttribute("note", note);

            model.addAttribute(
                    "currentAmount",
                    savingGoalService.getCurrentAmount(id, email)
            );

            model.addAttribute(
                    "remainingAmount",
                    savingGoalService.getRemainingAmount(id, email)
            );

            // Trả về danh sách cùng modal đang mở.
            return "user/saving_goal";
        }
    }

    // =========================================================
    // 9. FORM ĐIỀU CHỈNH KẾ HOẠCH
    // GET /saving-goals/{id}/plan
    // =========================================================

    @GetMapping("/{id}/plan")
    public String planForm(
            @PathVariable Long id,
            Authentication authentication,
            Model model
    ) {
        String email = authentication.getName();

        addCommonData(email, model);

        model.addAttribute(
                "goal",
                savingGoalService.getGoal(id, email)
        );

        model.addAttribute(
                "currentAmount",
                savingGoalService.getCurrentAmount(id, email)
        );

        model.addAttribute(
                "remainingAmount",
                savingGoalService.getRemainingAmount(id, email)
        );

        return "user/saving_goal_plan";
    }

    // =========================================================
    // 10. CẬP NHẬT KẾ HOẠCH
    // POST /saving-goals/{id}/plan
    // =========================================================

    @PostMapping("/{id}/plan")
    public String updatePlan(
            @PathVariable Long id,
            Authentication authentication,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate newDeadline,

            @RequestParam String newFrequency,

            Model model,
            RedirectAttributes redirectAttributes
    ) {
        String email = authentication.getName();

        try {
            savingGoalService.updatePlan(
                    id,
                    email,
                    newDeadline,
                    newFrequency
            );

            redirectAttributes.addFlashAttribute(
                    "goalSuccess",
                   "Đã cập nhật kế hoạch thành công."
            );

            return "redirect:/saving-goals/" + id + "/plan";

        } catch (IllegalArgumentException e) {

            addCommonData(email, model);

            model.addAttribute(
                    "goal",
                    savingGoalService.getGoal(id, email)
            );

            model.addAttribute(
                    "currentAmount",
                    savingGoalService.getCurrentAmount(id, email)
            );

            model.addAttribute(
                    "remainingAmount",
                    savingGoalService.getRemainingAmount(id, email)
            );

            model.addAttribute("newDeadline", newDeadline);
            model.addAttribute("newFrequency", newFrequency);
            model.addAttribute("goalError", e.getMessage());

            return "user/saving_goal_plan";
        }
    }

    // =========================================================
    // 11. HOÀN TIỀN MỘT KHOẢN GÓP
    // POST /saving-goals/{id}/contributions/{contributionId}/return
    // =========================================================

    @PostMapping("/{id}/contributions/{contributionId}/return")
    public String returnContribution(
            @PathVariable Long id,
            @PathVariable Long contributionId,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        String email = authentication.getName();

        try {
            savingGoalService.returnContribution(
                    id,
                    contributionId,
                    email
            );

            redirectAttributes.addFlashAttribute(
                    "goalSuccess",
                    "Đã hoàn tiền về ví nguồn."
            );

        } catch (IllegalArgumentException e) {

            redirectAttributes.addFlashAttribute(
                    "goalError",
                    e.getMessage()
            );
        }

        return "redirect:/saving-goals/" + id;
    }

    // =========================================================
    // 12. HOÀN THÀNH MỤC TIÊU
    // POST /saving-goals/{id}/complete
    // =========================================================

    @PostMapping("/{id}/complete")
    public String complete(
            @PathVariable Long id,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        String email = authentication.getName();

        try {
            savingGoalService.completeGoal(id, email);

            redirectAttributes.addFlashAttribute(
                    "goalSuccess",
                    "Chúc mừng! Mục tiêu đã hoàn thành."
            );

        } catch (IllegalArgumentException e) {

            redirectAttributes.addFlashAttribute(
                    "goalError",
                    e.getMessage()
            );
        }

        return "redirect:/saving-goals/" + id;
    }

    // =========================================================
    // 13. XÓA VĨNH VIỄN MỤC TIÊU
    // POST /saving-goals/{id}/delete
    // =========================================================

    @PostMapping("/{id}/delete")
    public String delete(
            @PathVariable Long id,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        String email = authentication.getName();

        try {
            savingGoalService.deleteGoal(id, email);

            redirectAttributes.addFlashAttribute(
                    "goalSuccess",
                    "Đã xóa vĩnh viễn mục tiêu."
            );

        } catch (IllegalArgumentException e) {

            redirectAttributes.addFlashAttribute(
                    "goalError",
                    e.getMessage()
            );
        }

        return "redirect:/saving-goals";
    }

    // =========================================================
    // 14. DỮ LIỆU DANH SÁCH MỤC TIÊU
    // Chỉ lấy ACTIVE và COMPLETED
    // =========================================================

    private void addListData(
            String email,
            Model model
    ) {
        addCommonData(email, model);

        List<SavingGoal> activeGoals =
                savingGoalService.getGoalsByStatus(email, "ACTIVE");

        List<SavingGoal> completedGoals =
                savingGoalService.getGoalsByStatus(email, "COMPLETED");

        model.addAttribute("activeGoals", activeGoals);
        model.addAttribute("completedGoals", completedGoals);

        Map<Long, BigDecimal> currentAmountMap = new HashMap<>();
        Map<Long, BigDecimal> remainingAmountMap = new HashMap<>();
        Map<Long, BigDecimal> progressMap = new HashMap<>();

        for (SavingGoal goal : activeGoals) {

            Long goalId = goal.getId();

            currentAmountMap.put(
                    goalId,
                    savingGoalService.getCurrentAmount(goalId, email)
            );

            remainingAmountMap.put(
                    goalId,
                    savingGoalService.getRemainingAmount(goalId, email)
            );

            progressMap.put(
                    goalId,
                    savingGoalService.getProgressPercent(goalId, email)
            );
        }

        model.addAttribute(
                "goalCurrentAmountMap",
                currentAmountMap
        );

        model.addAttribute(
                "goalRemainingAmountMap",
                remainingAmountMap
        );

        model.addAttribute(
                "goalProgressMap",
                progressMap
        );
    }

    // =========================================================
    // 15. DỮ LIỆU DÙNG CHUNG
    // =========================================================

    private void addCommonData(
            String email,
            Model model
    ) {
        User user = userService.findByEmail(email);

        if (user == null) {
            throw new IllegalArgumentException(
                    "Không tìm thấy tài khoản."
            );
        }

        model.addAttribute("user", user);
        model.addAttribute("currentPage", "saving-goals");

        model.addAttribute(
                "wallets",
                savingGoalService.getWallets(email)
        );
    }

    // =========================================================
    // 16. KHỞI TẠO FORM MỤC TIÊU MỚI
    // =========================================================

    private SavingGoal newGoalForm() {
        SavingGoal goal = new SavingGoal();

        goal.setGoalType("SAVING");
        goal.setStartDate(LocalDate.now());
        goal.setFrequency("MONTHLY");
        goal.setStatus("ACTIVE");

        return goal;
    }
}