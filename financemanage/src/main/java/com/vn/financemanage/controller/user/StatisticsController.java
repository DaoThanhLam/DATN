package com.vn.financemanage.controller.user;

import com.vn.financemanage.entity.User;
import com.vn.financemanage.service.StatisticsService;
import com.vn.financemanage.service.UserService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;

@Controller
@RequestMapping("/statistics")
public class StatisticsController {

    private final StatisticsService statisticsService;
    private final UserService userService;

    public StatisticsController(
            StatisticsService statisticsService,
            UserService userService
    ) {
        this.statisticsService = statisticsService;
        this.userService = userService;
    }

    // =====================================================
    // TRANG THỐNG KÊ TÀI CHÍNH
    // GET /statistics
    // =====================================================

    @GetMapping
    public String statistics(
            Authentication authentication,

            @RequestParam(defaultValue = "month")
            String period,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate,

            Model model
    ) {
        String email = authentication.getName();

        User user = userService.findByEmail(email);

        if (user == null) {
            throw new IllegalArgumentException(
                    "Không tìm thấy tài khoản."
            );
        }

        model.addAttribute("user", user);
        model.addAttribute("currentPage", "statistics");

        model.addAllAttributes(
                statisticsService.buildStatistics(
                        email,
                        period,
                        startDate,
                        endDate
                )
        );

        return "user/statistics";
    }
}