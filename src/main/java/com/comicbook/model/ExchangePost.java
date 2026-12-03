package com.comicbook.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "exchange_posts")
public class ExchangePost {

    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, length = 64)
    private String userId;

    @Column(length = 150)
    private String userName;

    @Column(nullable = false, length = 300)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false, length = 255)
    private String offeredComic;

    @Column(length = 255)
    private String wantedComic;

    @Column(length = 120)
    private String conditionName;

    @Column(length = 180)
    private String author;

    @Column(length = 255)
    private String contactDetails;

    @Column(length = 500)
    private String image;

    @Column(nullable = false, length = 20)
    private String status = "active"; // active, completed, closed

    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (id == null || id.isBlank()) id = UUID.randomUUID().toString();
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getOfferedComic() { return offeredComic; }
    public void setOfferedComic(String offeredComic) { this.offeredComic = offeredComic; }
    public String getWantedComic() { return wantedComic; }
    public void setWantedComic(String wantedComic) { this.wantedComic = wantedComic; }
    public String getConditionName() { return conditionName; }
    public void setConditionName(String conditionName) { this.conditionName = conditionName; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getContactDetails() { return contactDetails; }
    public void setContactDetails(String contactDetails) { this.contactDetails = contactDetails; }
    public String getImage() { return image; }
    public void setImage(String image) { this.image = image; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
