package com.comicbook.model;

import com.comicbook.model.enums.CatalogCategory;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "catalog_options")
public class CatalogOption {

    @Id
    @Column(length = 64)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CatalogCategory category;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 150)
    private String subName;

    @Column(length = 1000)
    private String description;

    @Column(length = 500)
    private String caution;

    @Column(length = 150)
    private String usageLevel;

    private Integer sortValue;
    private boolean auctionDisabled = false;
    private boolean specialEdition = false;
    private boolean remarkable = false;
    private boolean deleted = false;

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

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public CatalogCategory getCategory() { return category; }
    public void setCategory(CatalogCategory category) { this.category = category; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSubName() { return subName; }
    public void setSubName(String subName) { this.subName = subName; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCaution() { return caution; }
    public void setCaution(String caution) { this.caution = caution; }
    public String getUsageLevel() { return usageLevel; }
    public void setUsageLevel(String usageLevel) { this.usageLevel = usageLevel; }
    public Integer getSortValue() { return sortValue; }
    public void setSortValue(Integer sortValue) { this.sortValue = sortValue; }
    public boolean isAuctionDisabled() { return auctionDisabled; }
    public void setAuctionDisabled(boolean auctionDisabled) { this.auctionDisabled = auctionDisabled; }
    public boolean isSpecialEdition() { return specialEdition; }
    public void setSpecialEdition(boolean specialEdition) { this.specialEdition = specialEdition; }
    public boolean isRemarkable() { return remarkable; }
    public void setRemarkable(boolean remarkable) { this.remarkable = remarkable; }
    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
