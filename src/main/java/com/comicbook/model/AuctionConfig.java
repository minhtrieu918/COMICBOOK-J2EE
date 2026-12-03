package com.comicbook.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Entity
@Table(name = "auction_configs")
public class AuctionConfig {

    @Id
    @Column(length = 64)
    private String id = "default";

    private int bidIncrementPercent = 5;
    private int depositPercent = 120;
    private int buyNowMultiplier = 20;
    private int paymentDays = 7;
    private boolean deleted = false;

    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    public void touch() {
        updatedAt = LocalDateTime.now();
    }

    public BigDecimal bidIncrementFor(BigDecimal startingBid) {
        BigDecimal raw = startingBid.multiply(BigDecimal.valueOf(bidIncrementPercent))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return roundToNearestThousand(raw).max(BigDecimal.valueOf(1000));
    }

    public BigDecimal depositFor(BigDecimal startingBid) {
        BigDecimal raw = startingBid.multiply(BigDecimal.valueOf(depositPercent))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return roundToNearestThousand(raw).max(BigDecimal.valueOf(1000));
    }

    public BigDecimal maxBuyNowFor(BigDecimal startingBid) {
        return startingBid.multiply(BigDecimal.valueOf(buyNowMultiplier));
    }

    private BigDecimal roundToNearestThousand(BigDecimal value) {
        return value.divide(BigDecimal.valueOf(1000), 0, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(1000));
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public int getBidIncrementPercent() { return bidIncrementPercent; }
    public void setBidIncrementPercent(int bidIncrementPercent) { this.bidIncrementPercent = bidIncrementPercent; }
    public int getDepositPercent() { return depositPercent; }
    public void setDepositPercent(int depositPercent) { this.depositPercent = depositPercent; }
    public int getBuyNowMultiplier() { return buyNowMultiplier; }
    public void setBuyNowMultiplier(int buyNowMultiplier) { this.buyNowMultiplier = buyNowMultiplier; }
    public int getPaymentDays() { return paymentDays; }
    public void setPaymentDays(int paymentDays) { this.paymentDays = paymentDays; }
    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
