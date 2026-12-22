package com.vn.financemanage.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "transactions")
public class Transaction {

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
    // WALLET
    // =========================================================

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wallet_id", nullable = false)
    private Wallet wallet;


    // =========================================================
    // CATEGORY
    // =========================================================

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;


    // =========================================================
    // TYPE
    //
    // INCOME
    // EXPENSE
    // =========================================================

    @Column(nullable = false, length = 20)
    private String type;


    // =========================================================
    // TRANSACTION SUBTYPE
    //
    // NORMAL
    // REFUND
    // =========================================================

    @Column(
            name = "transaction_subtype",
            nullable = false,
            length = 20
    )
    private String transactionSubtype = "NORMAL";


    // =========================================================
    // RELATED TRANSACTION
    //
    // Chỉ dùng cho REFUND.
    //
    // REFUND
    //     ↓
    // relatedTransaction
    //     ↓
    // EXPENSE gốc
    // =========================================================

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "related_transaction_id")
    private Transaction relatedTransaction;


    // =========================================================
    // AMOUNT
    // =========================================================

    @Column(
            nullable = false,
            precision = 15,
            scale = 2
    )
    private BigDecimal amount;


    // =========================================================
    // DESCRIPTION
    // =========================================================

    @Column(length = 255)
    private String description;


    // =========================================================
    // TRANSACTION DATE
    // =========================================================

    @Column(
            name = "transaction_date",
            nullable = false
    )
    private LocalDate transactionDate;


    // =========================================================
    // CREATED / UPDATED
    // =========================================================

    @Column(
            name = "created_at",
            nullable = false
    )
    private LocalDateTime createdAt;


    @Column(
            name = "updated_at",
            nullable = false
    )
    private LocalDateTime updatedAt;


    // =========================================================
    // CREATE
    // =========================================================

    @PrePersist
    protected void onCreate() {

        LocalDateTime now =
                LocalDateTime.now();

        createdAt = now;
        updatedAt = now;
    }


    // =========================================================
    // UPDATE
    // =========================================================

    @PreUpdate
    protected void onUpdate() {

        updatedAt =
                LocalDateTime.now();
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


    public Wallet getWallet() {
        return wallet;
    }

    public void setWallet(Wallet wallet) {
        this.wallet = wallet;
    }


    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }


    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }


    public String getTransactionSubtype() {
        return transactionSubtype;
    }

    public void setTransactionSubtype(
            String transactionSubtype
    ) {
        this.transactionSubtype =
                transactionSubtype;
    }


    public Transaction getRelatedTransaction() {
        return relatedTransaction;
    }

    public void setRelatedTransaction(
            Transaction relatedTransaction
    ) {
        this.relatedTransaction =
                relatedTransaction;
    }


    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }


    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }


    public LocalDate getTransactionDate() {
        return transactionDate;
    }

    public void setTransactionDate(
            LocalDate transactionDate
    ) {
        this.transactionDate =
                transactionDate;
    }


    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}