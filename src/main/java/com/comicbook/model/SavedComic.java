package com.comicbook.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "saved_comics")
public class SavedComic {

    @Id
    @Column(length = 140)
    private String id; // userId_comicId

    @Column(nullable = false, length = 64)
    private String userId;

    @Column(nullable = false, length = 64)
    private String comicId;

    private LocalDateTime createdAt;

    public SavedComic() {}

    public SavedComic(String userId, String comicId) {
        this.id = userId + "_" + comicId;
        this.userId = userId;
        this.comicId = comicId;
    }

    @PrePersist
    public void prePersist() {
        if (id == null || id.isBlank()) id = userId + "_" + comicId;
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getComicId() { return comicId; }
    public void setComicId(String comicId) { this.comicId = comicId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
