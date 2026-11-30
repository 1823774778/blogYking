package com.deek.blog.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class ExtensionDtos {

    private ExtensionDtos() {
    }

    public record MomentReq(String content, String mediaJson, String tags,
                            Boolean visible, Boolean pinned, String authorName, String authorAvatar) {
    }

    public record MomentView(Long id, String content, List<Map<String, Object>> media,
                             String tags, boolean visible, boolean pinned,
                             long likeCount, long commentCount, String authorName, String authorAvatar,
                             LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    public record PhotoReq(String title, String description, String url, String cover,
                           String groupName, Integer sort) {
    }

    public record PhotoView(Long id, String title, String description, String url, String cover,
                            String groupName, int sort, LocalDateTime createdAt) {
    }

    public record LinkReq(String name, String url, String logo, String description,
                          String groupName, String email, String backlink, String feedUrls,
                          String status, Integer sort) {
    }

    public record LinkView(Long id, String name, String url, String logo, String description,
                           String groupName, String email, String backlink, String feedUrls,
                           String status, int sort, LocalDateTime createdAt) {
    }

    public record PageReq(String title, String slug, String summary, String content, String cover,
                          String template, String status, Boolean allowComment) {
    }

    public record PageView(Long id, String title, String slug, String summary, String content,
                           String cover, String template, String status, boolean allowComment,
                           LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    public record CategoryReq(String name, String slug, Long parentId, Integer sort) {
    }

    public record CategoryView(Long id, String name, String slug, Long parentId, int sort,
                               List<CategoryView> children) {
    }

    public record LinkApplyReq(String displayName, String url, String logo, String description,
                               String email, String backlink, String feedUrls,
                               String captchaId, String captchaCode) {
    }

    public record MessageReq(String content, Long parentId, String authorName) {
    }

    public record MessageView(Long id, String content, String authorName, String avatar,
                              Long parentId, boolean pinned, LocalDateTime createdAt,
                              List<MessageView> replies) {
    }
}
