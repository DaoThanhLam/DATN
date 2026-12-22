package com.vn.financemanage.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "debts")
public class Debt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // =========================================================
    // USER
    // =========================================================

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;


    // =========================================================
    // HƯỚNG KHOẢN NỢ
    //
    // BORROWED = mình nợ người khác
    // LENT     = người khác nợ mình
    // =========================================================

    @Column(nullable = false, length = 20)
    private String direction;


    // =========================================================
    // NGƯỜI LIÊN QUAN
    // =========================================================

    @Column(name = "person_name", nullable = false, length = 100)
    private String personName;


    // =========================================================
    // SỐ TIỀN NỢ BAN ĐẦU
    // =========================================================

    @Column(
            name = "original_amount",
            nullable = false,
            precision = 15,
            scale = 2
    )
    private BigDecimal originalAmount;


    // =========================================================
    // VÍ LIÊN QUAN KHI TẠO KHOẢN NỢ
    //
    // BORROWED:
    //     ví nhận tiền vay
    //
    // LENT:
    //     ví dùng để cho vay
    // =========================================================

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wallet_id", nullable = false)
    private Wallet wallet;


    // =========================================================
    // NGÀY BẮT ĐẦU
    // =========================================================

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;


    // =========================================================
    // HẠN TRẢ
    // =========================================================

    @Column(name = "deadline")
    private LocalDate deadline;


    // =========================================================
    // MÔ TẢ
    // =========================================================

    @Column(length = 255)
    private String description;


    // =========================================================
    // TRẠNG THÁI
    //
    // ACTIVE
    // PAID
    // CANCELLED
    // =========================================================

    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";


    // =========================================================
    // THỜI ĐIỂM HOÀN TẤT
    // =========================================================

    @Column(name = "completed_at")
    private LocalDateTime completedAt;


    // =========================================================
    // CREATE / UPDATE TIME
    // =========================================================

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;


    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;


    // =========================================================
    // PRE PERSIST
    // =========================================================

    @PrePersist
    protected void onCreate() {

        LocalDateTime now = LocalDateTime.now();

        createdAt = now;
        updatedAt = now;

        if (status == null) {
            status = "ACTIVE";
        }
    }


    // =========================================================
    // PRE UPDATE
    // =========================================================

    @PreUpdate
    protected void onUpdate() {

        updatedAt = LocalDateTime.now();
    }


    // =========================================================
    // GETTER / SETTER
    // =========================================================

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }


    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }


    public String getDirection() {
        return direction;
    }

    public void setDirection(String direction) {
        this.direction = direction;
    }


    public String getPersonName() {
        return personName;
    }

    public void setPersonName(String personName) {
        this.personName = personName;
    }


    public BigDecimal getOriginalAmount() {
        return originalAmount;
    }

    public void setOriginalAmount(BigDecimal originalAmount) {
        this.originalAmount = originalAmount;
    }


    public Wallet getWallet() {
        return wallet;
    }

    public void setWallet(Wallet wallet) {
        this.wallet = wallet;
    }


    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }


    public LocalDate getDeadline() {
        return deadline;
    }

    public void setDeadline(LocalDate deadline) {
        this.deadline = deadline;
    }


    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }


    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }


    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }


    public LocalDateTime getCreatedAt() {
        return createdAt;
    }


    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}