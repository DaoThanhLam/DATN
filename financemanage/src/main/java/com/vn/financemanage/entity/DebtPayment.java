package com.vn.financemanage.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "debt_payments")
public class DebtPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // =========================================================
    // KHOẢN NỢ
    // =========================================================

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "debt_id", nullable = false)
    private Debt debt;


    // =========================================================
    // VÍ SỬ DỤNG TRONG LẦN THANH TOÁN
    //
    // BORROWED:
    //     mình trả tiền từ ví này
    //
    // LENT:
    //     người khác trả tiền vào ví này
    // =========================================================

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wallet_id", nullable = false)
    private Wallet wallet;


    // =========================================================
    // SỐ TIỀN THANH TOÁN
    // =========================================================

    @Column(
            nullable = false,
            precision = 15,
            scale = 2
    )
    private BigDecimal amount;


    // =========================================================
    // NGÀY THANH TOÁN
    // =========================================================

    @Column(name = "payment_date", nullable = false)
    private LocalDate paymentDate;


    // =========================================================
    // GHI CHÚ
    // =========================================================

    @Column(length = 255)
    private String note;


    // =========================================================
    // THỜI GIAN TẠO
    // =========================================================

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;


    // =========================================================
    // PRE PERSIST
    // =========================================================

    @PrePersist
    protected void onCreate() {

        if (paymentDate == null) {
            paymentDate = LocalDate.now();
        }

        createdAt = LocalDateTime.now();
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


    public Debt getDebt() {
        return debt;
    }

    public void setDebt(Debt debt) {
        this.debt = debt;
    }


    public Wallet getWallet() {
        return wallet;
    }

    public void setWallet(Wallet wallet) {
        this.wallet = wallet;
    }


    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }


    public LocalDate getPaymentDate() {
        return paymentDate;
    }

    public void setPaymentDate(LocalDate paymentDate) {
        this.paymentDate = paymentDate;
    }


    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }


    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}