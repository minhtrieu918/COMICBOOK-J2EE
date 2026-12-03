package com.comicbook.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "seller_follows")
public class SellerFollow {

    @Id
    @Column(length = 140)
    private String id; // userId_sellerUid

    @Column(nullable = false, length = 64)
    private String userId;

    @Column(nullable = false, length = 64)
    private String sellerUid;

    private LocalDateTime createdAt;

    public SellerFollow() {}

    public SellerFollow(String userId, String sellerUid) {
        this.id = userId + "_" + sellerUid;
        this.userId = userId;
        this.sellerUid = sellerUid;
    }

    @PrePersist
    public void prePersist() {
        if (id == null || id.isBlank()) id = userId + "_" + sellerUid;
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getSellerUid() { return sellerUid; }
    public void setSellerUid(String sellerUid) { this.sellerUid = sellerUid; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
