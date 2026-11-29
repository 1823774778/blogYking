package com.deek.blog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * 已安装的博客主题。主题包可以是 Halo 风格 zip，也可以是本博客后续扩展的原生包。
 * 主题元数据与设置表单都保留下来，前台只读取当前启用主题。
 */
@Entity
@Table(name = "blog_themes")
public class BlogTheme {

    @Id
    @Column(name = "theme_id", length = 64)
    private String id;

    @Column(nullable = false, length = 128)
    private String name;

    @Column(length = 32)
    private String version;

    @Column(length = 128)
    private String author;

    @Column(length = 512)
    private String authorUrl;

    @Column(length = 1200)
    private String description;

    @Column(length = 512)
    private String homepage;

    @Column(length = 512)
    private String repository;

    @Column(length = 512)
    private String issues;

    @Column(length = 64)
    private String license;

    @Column(length = 128)
    private String requiresVersion;

    @Column(length = 512)
    private String previewUrl;

    @Column(length = 512)
    private String logoUrl;

    @Column(length = 512)
    private String storagePath;

    @Column(length = 256)
    private String packageName;

    /** builtin / halo-zip */
    @Column(nullable = false, length = 24)
    private String source = "halo-zip";

    /** 当前运行时是否能真正渲染该主题；未适配的 Halo 主题只保存元数据。 */
    @Column(nullable = false)
    private boolean renderable = false;

    @Column(nullable = false)
    private boolean active = false;

    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String manifestJson;

    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String settingsSchemaJson;

    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String settingsJson;

    @Column(nullable = false, updatable = false)
    private LocalDateTime installedAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getAuthorUrl() {
        return authorUrl;
    }

    public void setAuthorUrl(String authorUrl) {
        this.authorUrl = authorUrl;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getHomepage() {
        return homepage;
    }

    public void setHomepage(String homepage) {
        this.homepage = homepage;
    }

    public String getRepository() {
        return repository;
    }

    public void setRepository(String repository) {
        this.repository = repository;
    }

    public String getIssues() {
        return issues;
    }

    public void setIssues(String issues) {
        this.issues = issues;
    }

    public String getLicense() {
        return license;
    }

    public void setLicense(String license) {
        this.license = license;
    }

    public String getRequiresVersion() {
        return requiresVersion;
    }

    public void setRequiresVersion(String requiresVersion) {
        this.requiresVersion = requiresVersion;
    }

    public String getPreviewUrl() {
        return previewUrl;
    }

    public void setPreviewUrl(String previewUrl) {
        this.previewUrl = previewUrl;
    }

    public String getLogoUrl() {
        return logoUrl;
    }

    public void setLogoUrl(String logoUrl) {
        this.logoUrl = logoUrl;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public void setStoragePath(String storagePath) {
        this.storagePath = storagePath;
    }

    public String getPackageName() {
        return packageName;
    }

    public void setPackageName(String packageName) {
        this.packageName = packageName;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public boolean isRenderable() {
        return renderable;
    }

    public void setRenderable(boolean renderable) {
        this.renderable = renderable;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getManifestJson() {
        return manifestJson;
    }

    public void setManifestJson(String manifestJson) {
        this.manifestJson = manifestJson;
    }

    public String getSettingsSchemaJson() {
        return settingsSchemaJson;
    }

    public void setSettingsSchemaJson(String settingsSchemaJson) {
        this.settingsSchemaJson = settingsSchemaJson;
    }

    public String getSettingsJson() {
        return settingsJson;
    }

    public void setSettingsJson(String settingsJson) {
        this.settingsJson = settingsJson;
    }

    public LocalDateTime getInstalledAt() {
        return installedAt;
    }

    public void setInstalledAt(LocalDateTime installedAt) {
        this.installedAt = installedAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
