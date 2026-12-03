package com.comicbook.model;

import com.comicbook.model.enums.AuctionStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "auctions")
public class Auction {

    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, length = 64)
    private String sellerUid;

    @Column(length = 180)
    private String sellerName;

    @Column(nullable = false, length = 64)
    private String comicId;

    @Column(length = 64)
    private String requestId;

    @Column(nullable = false, length = 300)
    private String title;

    @Column(length = 500)
    private String coverImage;

    @Column(nullable = false, precision = 18, scale = 0)
    private BigDecimal startingBid;

    @Column(nullable = false, precision = 18, scale = 0)
    private BigDecimal currentBid;

    @Column(precision = 18, scale = 0)
    private BigDecimal buyNowPrice;

    @Column(nullable = false, precision = 18, scale = 0)
    private BigDecimal bidIncrement;

    @Column(nullable = false, precision = 18, scale = 0)
    private BigDecimal depositAmount;

    private LocalDateTime startAt;
    private LocalDateTime endAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AuctionStatus status = AuctionStatus.ACTIVE;

    private int bidCount = 0;

    @Column(length = 64)
    private String highestBidderUid;

    @Column(length = 150)
    private String highestBidderName;

    @Column(length = 64)
    private String winnerUid;

    @Column(precision = 18, scale = 0)
    private BigDecimal winningPrice;

    private LocalDateTime paymentDeadline;
    private boolean paid = false;

    @Column(length = 64)
    private String orderId;

    @Column(length = 40)
    private String outcome;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (id == null || id.isBlank()) id = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public BigDecimal getMinimumNextBid() {
        BigDecimal base = currentBid != null ? currentBid : startingBid;
        BigDecimal inc = bidIncrement != null ? bidIncrement : BigDecimal.valueOf(1000);
        return base.add(inc);
    }

    public String getResolvedCoverImage() {
        if (coverImage == null || coverImage.isBlank()) {
            return "/assets/create-comics/comic-2.jpg";
        }
        if (coverImage.startsWith("http://") || coverImage.startsWith("https://") || coverImage.startsWith("/")) {
            return coverImage;
        }
        return "/" + coverImage;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getSellerUid() { return sellerUid; }
    public void setSellerUid(String sellerUid) { this.sellerUid = sellerUid; }
    public String getSellerName() { return sellerName; }
    public void setSellerName(String sellerName) { this.sellerName = sellerName; }
    public String getComicId() { return comicId; }
    public void setComicId(String comicId) { this.comicId = comicId; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getCoverImage() { return coverImage; }
    public void setCoverImage(String coverImage) { this.coverImage = coverImage; }
    public BigDecimal getStartingBid() { return startingBid; }
    public void setStartingBid(BigDecimal startingBid) { this.startingBid = startingBid; }
    public BigDecimal getCurrentBid() { return currentBid; }
    public void setCurrentBid(BigDecimal currentBid) { this.currentBid = currentBid; }
    public BigDecimal getBuyNowPrice() { return buyNowPrice; }
    public void setBuyNowPrice(BigDecimal buyNowPrice) { this.buyNowPrice = buyNowPrice; }
    public BigDecimal getBidIncrement() { return bidIncrement; }
    public void setBidIncrement(BigDecimal bidIncrement) { this.bidIncrement = bidIncrement; }
    public BigDecimal getDepositAmount() { return depositAmount; }
    public void setDepositAmount(BigDecimal depositAmount) { this.depositAmount = depositAmount; }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime startAt) { this.startAt = startAt; }
    public LocalDateTime getEndAt() { return endAt; }
    public void setEndAt(LocalDateTime endAt) { this.endAt = endAt; }
    public AuctionStatus getStatus() { return status; }
    public void setStatus(AuctionStatus status) { this.status = status; }
    public int getBidCount() { return bidCount; }
    public void setBidCount(int bidCount) { this.bidCount = bidCount; }
    public String getHighestBidderUid() { return highestBidderUid; }
    public void setHighestBidderUid(String highestBidderUid) { this.highestBidderUid = highestBidderUid; }
    public String getHighestBidderName() { return highestBidderName; }
    public void setHighestBidderName(String highestBidderName) { this.highestBidderName = highestBidderName; }
    public String getWinnerUid() { return winnerUid; }
    public void setWinnerUid(String winnerUid) { this.winnerUid = winnerUid; }
    public BigDecimal getWinningPrice() { return winningPrice; }
    public void setWinningPrice(BigDecimal winningPrice) { this.winningPrice = winningPrice; }
    public LocalDateTime getPaymentDeadline() { return paymentDeadline; }
    public void setPaymentDeadline(LocalDateTime paymentDeadline) { this.paymentDeadline = paymentDeadline; }
    public boolean isPaid() { return paid; }
    public void setPaid(boolean paid) { this.paid = paid; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public String getOutcome() { return outcome; }
    public void setOutcome(String outcome) { this.outcome = outcome; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
