package com.comicbook.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "chat_rooms")
public class ChatRoom {

    @Id
    @Column(length = 64)
    private String id;

    @Column(length = 200)
    private String title;

    @Column(nullable = false, length = 64)
    private String userAId;

    @Column(length = 150)
    private String userAName;

    @Column(nullable = false, length = 64)
    private String userBId;

    @Column(length = 150)
    private String userBName;

    @Column(length = 500)
    private String lastMessage;

    @Column(length = 64)
    private String lastSenderId;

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

    public String getPartnerName(String currentUserId) {
        if (currentUserId != null && currentUserId.equals(userAId)) {
            return userBName != null ? userBName : "Người dùng";
        }
        return userAName != null ? userAName : "Người dùng";
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getUserAId() { return userAId; }
    public void setUserAId(String userAId) { this.userAId = userAId; }
    public String getUserAName() { return userAName; }
    public void setUserAName(String userAName) { this.userAName = userAName; }
    public String getUserBId() { return userBId; }
    public void setUserBId(String userBId) { this.userBId = userBId; }
    public String getUserBName() { return userBName; }
    public void setUserBName(String userBName) { this.userBName = userBName; }
    public String getLastMessage() { return lastMessage; }
    public void setLastMessage(String lastMessage) { this.lastMessage = lastMessage; }
    public String getLastSenderId() { return lastSenderId; }
    public void setLastSenderId(String lastSenderId) { this.lastSenderId = lastSenderId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
