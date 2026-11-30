package com.deek.blog.service;

import com.deek.blog.common.BizException;
import com.deek.blog.dto.ThemeDtos.ThemeDetail;
import com.deek.blog.dto.ThemeDtos.ThemeGroup;
import com.deek.blog.theme.ThemePackageExtractor;
import com.deek.blog.dto.ThemeDtos.ThemeList;
import com.deek.blog.dto.ThemeDtos.ThemeSummary;
import com.deek.blog.entity.BlogTheme;
import com.deek.blog.repository.BlogThemeRepository;
import com.deek.blog.service.storage.StoragePathResolver;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
public class ThemeService {

    private static final Logger log = LoggerFactory.getLogger(ThemeService.class);
    private static final long MAX_THEME_PACKAGE = 32L * 1024 * 1024;
    private static final long MAX_META_FILE = 4L * 1024 * 1024;
    private static final long MAX_PREVIEW_FILE = 8L * 1024 * 1024;
    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "gif", "avif");
    private static final String BUILTIN_THEME_ID = "theme-mochi";

    private final BlogThemeRepository repository;
    private final ThemePackageParser packageParser;
    private final ThemePackageExtractor packageExtractor;
    private final StoragePathResolver storagePaths;
    private final ObjectMapper objectMapper;

    public ThemeService(BlogThemeRepository repository, ThemePackageParser packageParser,
                        ThemePackageExtractor packageExtractor, StoragePathResolver storagePaths,
                        ObjectMapper objectMapper) {
        this.repository = repository;
        this.packageParser = packageParser;
        this.packageExtractor = packageExtractor;
        this.storagePaths = storagePaths;
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void init() {
        try {
            ensureBuiltinMochi();
        } catch (Exception e) {
            log.error("初始化内置 Mochi 主题失败", e);
        }
    }

    public ThemeList list() {
        List<BlogTheme> themes = repository.findAllByOrderByActiveDescInstalledAtDesc();
        List<ThemeSummary> summaries = themes.stream().map(this::summary).toList();
        int active = (int) summaries.stream().filter(ThemeSummary::active).count();
        return new ThemeList(summaries, active, summaries.size() - active);
    }

    public ThemeDetail detail(String id) {
        BlogTheme theme = require(id);
        return new ThemeDetail(summary(theme), readGroups(theme), readMap(theme.getSettingsJson()),
                readMap(theme.getManifestJson()));
    }

    public ThemeSummary activate(String id) {
        BlogTheme target = require(id);
        if (!target.isRenderable()) {
            throw new BizException("这个主题包缺少 templates/index.html，暂时不能启用。请换一个完整的 Halo 主题包。");
        }
        List<BlogTheme> all = repository.findAll();
        for (BlogTheme theme : all) {
            theme.setActive(target.getId().equals(theme.getId()));
            theme.setUpdatedAt(LocalDateTime.now());
            repository.save(theme);
        }
        return summary(repository.findById(id).orElse(target));
    }

    public ThemeSummary importPackage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择主题 zip 包");
        }
        if (file.getSize() > MAX_THEME_PACKAGE) {
            throw new BizException("主题包不能超过 32MB");
        }
        String filename = file.getOriginalFilename() == null ? "theme.zip" : file.getOriginalFilename();
        if (!filename.toLowerCase(Locale.ROOT).endsWith(".zip")) {
            throw new BizException("只支持 .zip 主题包");
        }
        try {
            PackageContent content = readPackage(file);
            ThemePackageParser.ParsedManifest manifest = packageParser.parseManifest(
                    content.manifestText, content.fallbackId, filename);
            ThemePackageParser.ParsedSettings settings = content.settingsText == null
                    ? new ThemePackageParser.ParsedSettings(List.of(), new LinkedHashMap<>())
                    : packageParser.parseSettings(content.settingsText);

            BlogTheme theme = repository.findById(manifest.id()).orElseGet(BlogTheme::new);
            boolean existing = theme.getId() != null;
            theme.setId(manifest.id());
            theme.setName(manifest.name());
            theme.setVersion(manifest.version());
            theme.setAuthor(manifest.author());
            theme.setAuthorUrl(manifest.authorUrl());
            theme.setDescription(manifest.description());
            theme.setHomepage(manifest.homepage());
            theme.setRepository(manifest.repository());
            theme.setIssues(manifest.issues());
            theme.setLicense(manifest.license());
            theme.setRequiresVersion(manifest.requiresVersion());
            if (!existing || !"builtin".equals(theme.getSource())) {
                theme.setSource("halo-zip");
            }
            theme.setRenderable(BUILTIN_THEME_ID.equals(manifest.id()));
            theme.setPackageName(filename);
            if (!existing) {
                theme.setInstalledAt(LocalDateTime.now());
                theme.setActive(false);
            }

            Path dir = ensureThemeDir(manifest.id());
            theme.setStoragePath(dir.toString());

            if (content.preview != null) {
                String ext = imageExtension(content.previewName);
                Path preview = dir.resolve("preview." + ext);
                Files.write(preview, content.preview);
                theme.setPreviewUrl("/uploads/themes/" + manifest.id() + "/preview." + ext);
            }
            if (content.logo != null) {
                String ext = imageExtension(content.logoName);
                Path logo = dir.resolve("logo." + ext);
                Files.write(logo, content.logo);
                theme.setLogoUrl("/uploads/themes/" + manifest.id() + "/logo." + ext);
            }
            Path packageZip = dir.resolve("package.zip");
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, packageZip, StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                packageExtractor.extract(packageZip, dir);
            } catch (BizException e) {
                // 没有 templates 的主题仍保留为“仅导入”，不阻断主题库管理。
                log.info("主题 {} 没有可运行模板: {}", manifest.id(), e.getMessage());
            }
            theme.setRenderable(packageExtractor.hasTemplates(dir));

            theme.setManifestJson(objectMapper.writeValueAsString(manifest.raw()));
            theme.setSettingsSchemaJson(objectMapper.writeValueAsString(settings.groups()));

            Map<String, Object> mergedSettings = new LinkedHashMap<>(settings.defaults());
            if (existing) {
                mergedSettings.putAll(readMap(theme.getSettingsJson()));
            }
            theme.setSettingsJson(objectMapper.writeValueAsString(mergedSettings));
            theme.setUpdatedAt(LocalDateTime.now());
            repository.save(theme);
            return summary(theme);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.warn("导入主题包失败: {}", e.getMessage());
            throw new BizException("主题包解析失败：" + e.getMessage());
        }
    }

    @Transactional
    public ThemeDetail updateSettings(String id, Map<String, Object> values) {
        BlogTheme theme = require(id);
        Map<String, Object> merged = readMap(theme.getSettingsJson());
        if (values != null) {
            for (Map.Entry<String, Object> entry : values.entrySet()) {
                if (entry.getKey() != null && !entry.getKey().isBlank()) {
                    merged.put(entry.getKey(), normalizeSettingValue(entry.getValue()));
                }
            }
        }
        theme.setSettingsJson(writeJson(merged));
        theme.setUpdatedAt(LocalDateTime.now());
        repository.save(theme);
        return detail(id);
    }

    @Transactional
    public void delete(String id) {
        BlogTheme theme = require(id);
        if (theme.isActive()) {
            throw new BizException("正在使用的主题不能删除");
        }
        if ("builtin".equals(theme.getSource())) {
            throw new BizException("内置主题不能删除");
        }
        repository.delete(theme);
        Path dir = theme.getStoragePath() == null || theme.getStoragePath().isBlank()
                ? null : Path.of(theme.getStoragePath());
        if (dir != null && Files.exists(dir)) {
            try (var walk = Files.walk(dir)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException ignored) {
                        // 删除失败不影响主题记录移除
                    }
                });
            } catch (IOException ignored) {
                // 目录清理失败不影响主题记录移除
            }
        }
    }

    public Map<String, Object> publicTheme() {
        BlogTheme theme = repository.findFirstByActiveTrue().orElse(null);
        if (theme == null) {
            theme = repository.findById(BUILTIN_THEME_ID).orElse(null);
        }
        if (theme == null) {
            return Map.of("id", BUILTIN_THEME_ID, "name", "Mochi", "settings", Map.of());
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", theme.getId());
        result.put("name", theme.getName());
        result.put("description", theme.getDescription());
        result.put("previewUrl", theme.getPreviewUrl());
        result.put("logoUrl", theme.getLogoUrl());
        result.put("settings", readMap(theme.getSettingsJson()));
        return result;
    }

    public Map<String, Object> settingValue(String key) {
        return readMap(repository.findFirstByActiveTrue()
                .map(BlogTheme::getSettingsJson)
                .orElse(null));
    }

    /** 当前启用的主题。主题运行时用它定位模板目录和设置。 */
    public BlogTheme activeTheme() {
        return repository.findFirstByActiveTrue()
                .orElseGet(() -> repository.findById(BUILTIN_THEME_ID).orElse(null));
    }

    public BlogTheme theme(String id) {
        return require(id);
    }

    public Path themeRoot(BlogTheme theme) {
        return theme == null || theme.getStoragePath() == null ? null : Path.of(theme.getStoragePath());
    }

    public Map<String, Object> readSettings(BlogTheme theme) {
        return theme == null ? new LinkedHashMap<>() : readMap(theme.getSettingsJson());
    }

    public java.util.List<ThemeGroup> groupsOf(BlogTheme theme) {
        return theme == null ? java.util.List.of() : readGroups(theme);
    }

    private void ensureBuiltinMochi() throws IOException {
        String manifestText = readResource("theme-presets/theme-mochi/theme.yaml");
        String settingsText = readResource("theme-presets/theme-mochi/settings.yaml");
        ThemePackageParser.ParsedManifest manifest = packageParser.parseManifest(manifestText,
                BUILTIN_THEME_ID, "theme-mochi-1.0.0.zip");
        ThemePackageParser.ParsedSettings settings = packageParser.parseSettings(settingsText);

        Path dir = ensureThemeDir(BUILTIN_THEME_ID);
        Path preview = dir.resolve("preview.jpg");
        Path logo = dir.resolve("logo.webp");
        copyResource("theme-presets/theme-mochi/preview.jpg", preview);
        copyResource("theme-presets/theme-mochi/logo.webp", logo);
        Path packageZip = dir.resolve("package.zip");
        copyResource("theme-presets/theme-mochi/package.zip", packageZip);
        packageExtractor.extract(packageZip, dir);

        BlogTheme theme = repository.findById(BUILTIN_THEME_ID).orElseGet(BlogTheme::new);
        boolean fresh = theme.getId() == null;
        theme.setId(BUILTIN_THEME_ID);
        theme.setName(manifest.name());
        theme.setVersion(manifest.version());
        theme.setAuthor(manifest.author());
        theme.setAuthorUrl(manifest.authorUrl());
        theme.setDescription(manifest.description());
        theme.setHomepage(manifest.homepage());
        theme.setRepository(manifest.repository());
        theme.setIssues(manifest.issues());
        theme.setLicense(manifest.license());
        theme.setRequiresVersion(manifest.requiresVersion());
        theme.setPreviewUrl("/uploads/themes/" + BUILTIN_THEME_ID + "/preview.jpg");
        theme.setLogoUrl("/uploads/themes/" + BUILTIN_THEME_ID + "/logo.webp");
        theme.setStoragePath(dir.toString());
        theme.setPackageName("theme-mochi-1.0.0.zip");
        theme.setSource("builtin");
        theme.setRenderable(true);
        theme.setManifestJson(objectMapper.writeValueAsString(manifest.raw()));
        theme.setSettingsSchemaJson(objectMapper.writeValueAsString(settings.groups()));

        Map<String, Object> values = new LinkedHashMap<>(settings.defaults());
        if (!fresh) {
            values.putAll(readMap(theme.getSettingsJson()));
        }
        theme.setSettingsJson(objectMapper.writeValueAsString(values));
        if (fresh) {
            theme.setInstalledAt(LocalDateTime.now());
        }
        if (repository.findFirstByActiveTrue().isEmpty()) {
            theme.setActive(true);
        }
        theme.setUpdatedAt(LocalDateTime.now());
        repository.save(theme);
    }

    private PackageContent readPackage(MultipartFile file) throws IOException {
        String manifestText = null;
        String settingsText = null;
        int settingsRank = 99;
        byte[] preview = null;
        String previewName = null;
        int previewRank = 99;
        byte[] logo = null;
        String logoName = null;
        String fallbackId = file.getOriginalFilename() == null ? "imported-theme"
                : file.getOriginalFilename().replaceAll("(?i)\\.zip$", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9-]+", "-")
                .replaceAll("^-+|-+$", "");

        try (ZipInputStream zip = new ZipInputStream(file.getInputStream(), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory()) continue;
                String name = entry.getName().replace('\\', '/');
                if (name.contains("..")) continue;
                String lower = name.toLowerCase(Locale.ROOT);
                if ((lower.equals("theme.yaml") || lower.endsWith("/theme.yaml")
                        || lower.equals("theme.json") || lower.endsWith("/theme.json"))
                        && manifestText == null) {
                    manifestText = new String(readLimited(zip, MAX_META_FILE), StandardCharsets.UTF_8);
                    continue;
                }
                String cleaned = name.startsWith("./") ? name.substring(2) : name;
                boolean settingsFile = cleaned.equalsIgnoreCase("settings.yaml")
                        || cleaned.equalsIgnoreCase("settings.json")
                        || cleaned.equalsIgnoreCase("settings.yml");
                boolean nestedSettings = false;
                int slash = cleaned.indexOf('/');
                if (slash > 0) {
                    String dir = cleaned.substring(0, slash);
                    String fileName = cleaned.substring(slash + 1);
                    // 只接受主题包根目录或单层主题目录下的 settings.yaml，
                    // 避免把 .vscode/settings.json、docs/settings.yaml 当成主题设置。
                    nestedSettings = !dir.startsWith(".")
                            && (fileName.equalsIgnoreCase("settings.yaml")
                            || fileName.equalsIgnoreCase("settings.json")
                            || fileName.equalsIgnoreCase("settings.yml"));
                }
                int settingsFileRank = settingsFile ? 0 : (nestedSettings ? 1 : 99);
                if (settingsFileRank < settingsRank) {
                    settingsText = new String(readLimited(zip, MAX_META_FILE), StandardCharsets.UTF_8);
                    settingsRank = settingsFileRank;
                    continue;
                }
                if (settingsFile || nestedSettings) {
                    drain(zip);
                    continue;
                }
                if (isImage(lower)) {
                    int rank = previewRank(lower);
                    if (rank < previewRank) {
                        byte[] bytes = readLimited(zip, MAX_PREVIEW_FILE);
                        if (bytes.length > 0) {
                            preview = bytes;
                            previewName = name;
                            previewRank = rank;
                        }
                        continue;
                    }
                    if (lower.contains("logo") && logo == null) {
                        byte[] bytes = readLimited(zip, MAX_PREVIEW_FILE);
                        if (bytes.length > 0) {
                            logo = bytes;
                            logoName = name;
                        }
                        continue;
                    }
                }
                // 不把主题模板写入运行目录；元数据、预览和 zip 归档足够主题管理使用。
                drain(zip);
            }
        }
        if (manifestText == null) {
            throw new BizException("主题包缺少 theme.yaml 清单文件");
        }
        return new PackageContent(manifestText, settingsText, fallbackId, preview, previewName, logo, logoName);
    }

    private void drain(InputStream input) throws IOException {
        byte[] buffer = new byte[8192];
        while (input.read(buffer) != -1) {
            // 跳过未使用的主题资源。
        }
    }

    private byte[] readLimited(ZipInputStream input, long limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        long total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > limit) throw new BizException("主题包中的清单或预览图片过大");
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private boolean isImage(String lower) {
        for (String ext : IMAGE_EXTENSIONS) {
            if (lower.endsWith("." + ext)) return true;
        }
        return false;
    }

    private int previewRank(String lower) {
        if (lower.contains("mochi-preview") || lower.endsWith("/preview.jpg") || lower.endsWith("preview.png")
                || lower.endsWith("preview.webp") || lower.contains("/preview.")) return 0;
        if (lower.contains("screenshot")) return 1;
        if (lower.contains("preview")) return 2;
        if (lower.contains("cover")) return 4;
        return 99;
    }

    private String imageExtension(String name) {
        int dot = name == null ? -1 : name.lastIndexOf('.');
        String ext = dot >= 0 ? name.substring(dot + 1).toLowerCase(Locale.ROOT) : "jpg";
        return IMAGE_EXTENSIONS.contains(ext) ? ext : "jpg";
    }

    private Path ensureThemeDir(String id) throws IOException {
        Path base = storagePaths.root().resolve("themes").toAbsolutePath().normalize();
        Path dir = base.resolve(id).toAbsolutePath().normalize();
        if (!dir.startsWith(base)) throw new BizException("主题目录不合法");
        Files.createDirectories(dir);
        return dir;
    }

    private String readResource(String path) throws IOException {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private void copyResource(String path, Path target) throws IOException {
        Files.createDirectories(target.getParent());
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private BlogTheme require(String id) {
        return repository.findById(id)
                .orElseThrow(() -> BizException.notFound("主题不存在或已删除"));
    }

    private ThemeSummary summary(BlogTheme theme) {
        return new ThemeSummary(theme.getId(), theme.getName(), theme.getVersion(), theme.getAuthor(),
                theme.getAuthorUrl(), theme.getDescription(), theme.getHomepage(), theme.getRepository(),
                theme.getIssues(), theme.getLicense(), theme.getRequiresVersion(), theme.getPreviewUrl(),
                theme.getLogoUrl(), theme.getStoragePath(), theme.getPackageName(), theme.getSource(),
                theme.isRenderable(), theme.isActive(), theme.getInstalledAt(), theme.getUpdatedAt(),
                capabilities(theme));
    }

    /**
     * 后台入口按主题真实模板能力收口：主题没有实现的页面，不再展示会误导人的管理入口。
     * 核心业务（文章、评论数据、用户、角色、存储、通知、SMTP、AI、OTA）不在这里关闭。
     */
    public Map<String, Boolean> capabilities(BlogTheme theme) {
        java.nio.file.Path templates = themeRoot(theme);
        if (templates != null) templates = templates.resolve("templates");
        boolean hasMoments = exists(templates, "moments.html");
        boolean hasPhotos = exists(templates, "photos.html") || exists(templates, "photo.html");
        boolean hasLinks = exists(templates, "links.html");
        boolean hasPages = exists(templates, "page.html") || exists(templates, "pages.html");
        boolean hasComments = contains(templates, "post.html", "halo:comment");
        boolean hasRegister = exists(templates, "register.html") || exists(templates, "signup.html");
        boolean hasSearch = exists(templates, "search.html") || contains(templates, "index.html", "search");
        boolean hasMusic = contains(templates, "index.html", "music")
                || contains(templates, "layout.html", "music");
        boolean hasAnnouncement = theme.getSettingsSchemaJson() != null
                && theme.getSettingsSchemaJson().contains("announcement");
        String schema = theme.getSettingsSchemaJson() == null ? "" : theme.getSettingsSchemaJson();
        boolean hasCustomCode = schema.contains("customHead") || schema.contains("customFooter");
        boolean hasHero = schema.contains("heroTitle") || schema.contains("heroSubtitle");
        Map<String, Boolean> result = new java.util.LinkedHashMap<>();
        result.put("comments", hasComments);
        result.put("extensions", hasMoments || hasPhotos || hasLinks || hasPages);
        result.put("moments", hasMoments);
        result.put("photos", hasPhotos);
        result.put("links", hasLinks);
        result.put("pages", hasPages);
        result.put("navigation", true);
        result.put("announcement", hasAnnouncement);
        result.put("music", hasMusic);
        result.put("hero", hasHero);
        result.put("customCode", hasCustomCode);
        result.put("registration", hasRegister);
        result.put("search", hasSearch);
        return result;
    }

    private boolean exists(java.nio.file.Path dir, String file) {
        return dir != null && java.nio.file.Files.isRegularFile(dir.resolve(file));
    }

    private boolean contains(java.nio.file.Path dir, String file, String needle) {
        if (dir == null) return false;
        java.nio.file.Path target = dir.resolve(file);
        if (!java.nio.file.Files.isRegularFile(target)) return false;
        try {
            return java.nio.file.Files.readString(target).contains(needle);
        } catch (java.io.IOException e) {
            return false;
        }
    }

    private List<ThemeGroup> readGroups(BlogTheme theme) {
        return readList(theme.getSettingsSchemaJson());
    }

    private List<ThemeGroup> readList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }

    private Object normalizeSettingValue(Object value) {
        if (!(value instanceof String text)) return value;
        String trimmed = text.trim();
        if ((trimmed.startsWith("[") && trimmed.endsWith("]"))
                || (trimmed.startsWith("{") && trimmed.endsWith("}"))) {
            try {
                return objectMapper.readValue(trimmed, Object.class);
            } catch (Exception ignored) {
                return value;
            }
        }
        return value;
    }

    private Map<String, Object> readMap(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new BizException("主题设置序列化失败");
        }
    }

    private record PackageContent(String manifestText, String settingsText, String fallbackId,
                                  byte[] preview, String previewName, byte[] logo, String logoName) {
    }
}
