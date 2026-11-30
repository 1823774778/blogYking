package com.deek.blog.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class ThemeDtos {

    private ThemeDtos() {
    }

    public record ThemeOption(String label, String value) {
    }

    public record ThemeField(String name, String label, String type, Object defaultValue,
                             List<ThemeOption> options, String help, String placeholder,
                             boolean required, String condition, Double min, Double max, Double step,
                             List<String> path) {
    }

    public record ThemeSection(String title, String description, List<ThemeField> fields) {
    }

    public record ThemeGroup(String key, String label, List<ThemeSection> sections) {
    }

    public record ThemeSummary(String id, String name, String version, String author, String authorUrl,
                               String description, String homepage, String repository, String issues,
                               String license, String requiresVersion, String previewUrl, String logoUrl,
                               String storagePath, String packageName, String source, boolean renderable,
                               boolean active, LocalDateTime installedAt, LocalDateTime updatedAt,
                               Map<String, Boolean> capabilities) {
    }

    public record ThemeDetail(ThemeSummary theme, List<ThemeGroup> groups, Map<String, Object> settings,
                              Map<String, Object> manifest) {
    }

    public record ThemeList(List<ThemeSummary> themes, int activeCount, int inactiveCount) {
    }
}
