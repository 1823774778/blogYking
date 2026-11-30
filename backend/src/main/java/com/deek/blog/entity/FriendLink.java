package com.deek.blog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "friend_links")
public class FriendLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(nullable = false, length = 512)
    private String url;

    @Column(length = 512)
    private String logo;

    @Column(length = 512)
    private String description;

    @Column(length = 128)
    private String groupName;

    @Column(length = 160)
    private String email;

    @Column(length = 512)
    private String backlink;

    @Column(columnDefinition = "TEXT")
    private String feedUrls;

    /** PENDING / APPROVED / REJECTED */
    @Column(nullable = false, length = 16)
    private String status = "APPROVED";

    @Column(nullable = false)
    private int sort = 0;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public String getLogo() { return logo; }
    public void setLogo(String logo) { this.logo = logo; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getGroupName() { return groupName; }
    public void setGroupName(String groupName) { this.groupName = groupName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getBacklink() { return backlink; }
    public void setBacklink(String backlink) { this.backlink = backlink; }
    public String getFeedUrls() { return feedUrls; }
    public void setFeedUrls(String feedUrls) { this.feedUrls = feedUrls; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getSort() { return sort; }
    public void setSort(int sort) { this.sort = sort; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
