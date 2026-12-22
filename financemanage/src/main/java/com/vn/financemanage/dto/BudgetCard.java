package com.vn.financemanage.dto;

import com.vn.financemanage.entity.Category;

import java.math.BigDecimal;
import java.time.LocalDate;

public class BudgetCard {

    private Long id;

    private Category category;

    private BigDecimal budgetAmount;

    private BigDecimal spentAmount;

    private BigDecimal remainingAmount;

    private BigDecimal percentage;

    private LocalDate startDate;

    private LocalDate endDate;

    private String level;


    public BudgetCard() {
    }


    public BudgetCard(
            Long id,
            Category category,
            BigDecimal budgetAmount,
            BigDecimal spentAmount,
            BigDecimal remainingAmount,
            BigDecimal percentage,
            LocalDate startDate,
            LocalDate endDate,
            String level
    ) {
        this.id = id;
        this.category = category;
        this.budgetAmount = budgetAmount;
        this.spentAmount = spentAmount;
        this.remainingAmount = remainingAmount;
        this.percentage = percentage;
        this.startDate = startDate;
        this.endDate = endDate;
        this.level = level;
    }


    public Long getId() {
        return id;
    }

    public Category getCategory() {
        return category;
    }

    public BigDecimal getBudgetAmount() {
        return budgetAmount;
    }

    public BigDecimal getSpentAmount() {
        return spentAmount;
    }

    public BigDecimal getRemainingAmount() {
        return remainingAmount;
    }

    public BigDecimal getPercentage() {
        return percentage;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public String getLevel() {
        return level;
    }
}