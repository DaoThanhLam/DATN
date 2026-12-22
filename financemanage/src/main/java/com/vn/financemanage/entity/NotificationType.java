
package com.vn.financemanage.entity;

public enum NotificationType {
    // Giao dịch
    TRANSACTION_INCOME,
    TRANSACTION_EXPENSE,
    
    // Ngân sách
    BUDGET_WARNING,
    BUDGET_EXCEEDED,

    // Quản lý nợ
    DEBT_UPCOMING,
    DEBT_DUE_TODAY,
    DEBT_OVERDUE,
    DEBT_PAID,

    // Mục tiêu tiết kiệm
    SAVING_50_PERCENT,
    SAVING_80_PERCENT,
    SAVING_COMPLETED,
    SAVING_BEHIND_PLAN
}
