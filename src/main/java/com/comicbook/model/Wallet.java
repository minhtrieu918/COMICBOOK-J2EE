package com.comicbook.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "wallets")
public class Wallet {

    @Id
    @Column(name = "user_id", length = 64)
    private String userId;

    @Column(nullable = false, precision = 18, scale = 0)
    private BigDecimal balance = BigDecimal.ZERO;

    @Column(nullable = false, precision = 18, scale = 0)
    private BigDecimal withdrawableBalance = BigDecimal.ZERO;

    @Column(nullable = false, precision = 18, scale = 0)
    private BigDecimal heldBalance = BigDecimal.ZERO;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Wallet() {}

    public Wallet(String userId) {
        this.userId = userId;
        this.balance = BigDecimal.ZERO;
        this.withdrawableBalance = BigDecimal.ZERO;
        this.heldBalance = BigDecimal.ZERO;
    }

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }
    public BigDecimal getWithdrawableBalance() { return withdrawableBalance; }
    public void setWithdrawableBalance(BigDecimal withdrawableBalance) { this.withdrawableBalance = withdrawableBalance; }
    public BigDecimal getHeldBalance() { return heldBalance; }
    public void setHeldBalance(BigDecimal heldBalance) { this.heldBalance = heldBalance; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
