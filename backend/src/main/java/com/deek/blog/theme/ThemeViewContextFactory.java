package com.deek.blog.theme;

import com.deek.blog.dto.ExtensionDtos.CategoryView;
import com.deek.blog.dto.ExtensionDtos.LinkView;
import com.deek.blog.dto.ExtensionDtos.MomentView;
import com.deek.blog.dto.ExtensionDtos.PageView;
import com.deek.blog.dto.ExtensionDtos.PhotoView;
import com.deek.blog.dto.ThemeDtos.ThemeField;
import com.deek.blog.dto.ThemeDtos.ThemeGroup;
import com.deek.blog.dto.ThemeDtos.ThemeSection;
import com.deek.blog.entity.BlogTheme;
import com.deek.blog.entity.Category;
import com.deek.blog.entity.Post;
import com.deek.blog.entity.SinglePage;
import com.deek.blog.entity.User;
import com.deek.blog.repository.CommentRepository;
import com.deek.blog.repository.PostRepository;
import com.deek.blog.repository.UserRepository;
import com.deek.blog.service.MarkdownService;
import com.deek.blog.service.NavigationService;
import com.deek.blog.service.SiteConfigService;
import com.deek.blog.service.ThemeService;
import com.deek.blog.service.ExtensionService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 把博客现有数据翻译成 Halo 主题能读的 Map 形状。 */
@Service
public class ThemeViewContextFactory {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ThemeService themeService;
    private final SiteConfigService siteConfigService;
    private final NavigationService navigationService;
    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final CommentRepository commentRepository;
    private final MarkdownService markdownService;
    private final ExtensionService extensions;

    @Value("${app.version:}")
    private String appVersion;

    public ThemeViewContextFactory(ThemeService themeService, SiteConfigService siteConfigService,
                                   NavigationService navigationService, PostRepository postRepository,
                                   UserRepository userRepository, CommentRepository commentRepository,
                                   MarkdownService markdownService, ExtensionService extensions) {
        this.themeService = themeService;
        this.siteConfigService = siteConfigService;
        this.navigationService = navigationService;
        this.postRepository = postRepository;
        this.userRepository = userRepository;
        this.commentRepository = commentRepository;
        this.markdownService = markdownService;
        this.extensions = extensions;
    }

    public Map<String, Object> base(BlogTheme theme, Locale locale, String basePath) {
        Map<String, Object> model = new LinkedHashMap<>();
        Map<String, String> config = siteConfigService.get();
        Map<String, Object> themeObject = themeObject(theme, config);
        List<Map<String, Object>> posts = publishedPosts().stream().map(this::postView).toList();
        Map<String, Object> site = siteObject(config, posts);
        Map<String, Object> primaryMenu = primaryMenu();

        model.put("theme", themeObject);
        model.put("site", site);
        model.put("menu", primaryMenu);
        model.put("menuFinder", menuFinder(primaryMenu));
        model.put("pluginFinder", pluginFinder());
        model.put("postFinder", postFinder(posts));
        model.put("singlePageFinder", singlePageFinder());
        model.put("tagFinder", tagFinder(posts));
        model.put("categoryFinder", categoryFinder(posts));
        model.put("tags", tagList(posts));
        model.put("categories", categoryList(posts));

        model.put("contributorFinder", contributorFinder(config));
        model.put("siteStatsFinder", siteStatsFinder(posts));
        model.put("momentFinder", momentFinder());
        model.put("photoFinder", photoFinder());
        model.put("linkFinder", linkFinder());
        model.put("links", linkList());
        model.put("groups", linkGroups());
        model.put("linkApplicationEnabled", true);
        model.put("photos", photoPage(1, 40, null));
        model.put("photoGroups", photoGroups());
        model.put("photoUrl", photoUrlObject());
        model.put("thumbnail", thumbnailObject());
        model.put("haloCommentEnabled", !"false".equalsIgnoreCase(config.getOrDefault("commentEnabled", "true")));
        model.put("basePath", basePath == null ? "" : basePath);
        model.put("locale", locale == null ? Locale.SIMPLIFIED_CHINESE : locale);
        return model;
    }

    public Map<String, Object> home(BlogTheme theme, Locale locale, String basePath, int page, int size) {
        Map<String, Object> model = base(theme, locale, basePath);
        List<Map<String, Object>> all = publishedPosts().stream().map(this::postView).toList();
        PageResult<Map<String, Object>> result = page(all, page, size,
                basePath, basePath + "/page/");
        model.put("posts", result);
        if (!result.items.isEmpty()) model.put("post", result.items.get(0));
        return model;
    }

    public Map<String, Object> post(BlogTheme theme, Locale locale, String basePath, Post source) {
        Map<String, Object> model = base(theme, locale, basePath);
        Map<String, Object> post = postView(source);
        model.put("post", post);
        model.put("haloCommentEnabled", source.isAllowComment()
                && !"false".equalsIgnoreCase(siteConfigService.get().getOrDefault("commentEnabled", "true")));
        return model;
    }

    public Map<String, Object> archives(BlogTheme theme, Locale locale, String basePath) {
        return archives(theme, locale, basePath, null, null);
    }

    public Map<String, Object> archives(BlogTheme theme, Locale locale, String basePath,
                                        Integer year, Integer month) {
        Map<String, Object> model = base(theme, locale, basePath);
        List<Map<String, Object>> all = publishedPosts().stream().map(this::postView).toList();
        List<Map<String, Object>> years = archiveYears(all, year, month);
        PageResult<Map<String, Object>> result = new PageResult<>(years, 1, 1, all.size(), basePath,
                basePath, 1);
        model.put("archives", result);
        model.put("archiveYear", year);
        model.put("archiveMonth", month);
        return model;
    }

    private List<Map<String, Object>> archiveYears(List<Map<String, Object>> all,
                                                  Integer year, Integer month) {
        Map<Integer, Map<Integer, List<Map<String, Object>>>> grouped = new LinkedHashMap<>();
        for (Map<String, Object> post : all) {
            Object value = ((Map<?, ?>) post.get("spec")).get("publishTime");
            LocalDateTime time = localDateTime(value);
            if (year != null && time.getYear() != year) continue;
            if (month != null && time.getMonthValue() != month) continue;
            grouped.computeIfAbsent(time.getYear(), k -> new LinkedHashMap<>())
                    .computeIfAbsent(time.getMonthValue(), k -> new ArrayList<>())
                    .add(post);
        }
        List<Map<String, Object>> years = new ArrayList<>();
        grouped.forEach((y, months) -> {
            List<Map<String, Object>> monthItems = new ArrayList<>();
            months.forEach((m, posts) -> monthItems.add(mapOf(
                    "month", m,
                    "name", m + " 月",
                    "posts", posts
            )));
            years.add(mapOf("year", y, "months", monthItems));
        });
        return years;
    }

    public Map<String, Object> tag(BlogTheme theme, Locale locale, String basePath, String tag) {
        Map<String, Object> model = base(theme, locale, basePath);
        List<Map<String, Object>> posts = publishedPosts().stream()
                .map(this::postView)
                .filter(post -> containsTag(post, tag))
                .toList();
        model.put("tag", tagView(tag, posts.size()));
        PageResult<Map<String, Object>> result = page(posts, 1, 10, basePath, basePath + "/page/");
        model.put("posts", result);
        model.put("post", result.items.isEmpty() ? placeholderPost(tag) : result.items.get(0));
        return model;
    }

    public Map<String, Object> category(BlogTheme theme, Locale locale, String basePath, String category) {
        Map<String, Object> model = base(theme, locale, basePath);
        List<Map<String, Object>> posts = publishedPosts().stream()
                .map(this::postView)
                .filter(post -> {
                    List<Map<String, Object>> categories = (List<Map<String, Object>>) post.get("categories");
                    return categories.stream().anyMatch(item -> category.equalsIgnoreCase(
                            stringValue(((Map<?, ?>) item.get("spec")).get("displayName"))));
                })
                .toList();
        model.put("category", categoryView(category, posts.size()));
        PageResult<Map<String, Object>> result = page(posts, 1, 10, basePath, basePath + "/page/");
        model.put("posts", result);
        model.put("post", result.items.isEmpty() ? placeholderPost(category) : result.items.get(0));
        return model;
    }

    public Map<String, Object> author(BlogTheme theme, Locale locale, String basePath, String name) {
        Map<String, Object> model = base(theme, locale, basePath);
        Map<String, Object> author = contributor(name, siteConfigService.get());
        author.put("spec", mapOf(
                "displayName", author.get("displayName"),
                "bio", author.get("bio"),
                "avatar", author.get("avatar"),
                "email", "",
                "website", ""));
        author.put("status", mapOf(
                "permalink", author.get("permalink"),
                "avatar", author.get("avatar")));
        List<Map<String, Object>> posts = publishedPosts().stream()
                .filter(post -> name == null || name.equalsIgnoreCase(post.getAuthorName()))
                .map(this::postView).toList();
        model.put("author", author);
        PageResult<Map<String, Object>> result = page(posts, 1, 10, basePath, basePath + "/page/");
        model.put("posts", result);
        model.put("post", result.items.isEmpty()
                ? placeholderPost(String.valueOf(author.get("displayName"))) : result.items.get(0));
        return model;
    }

    public Map<String, Object> search(BlogTheme theme, Locale locale, String basePath, String keyword) {
        Map<String, Object> model = base(theme, locale, basePath);
        String query = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        List<Map<String, Object>> posts = publishedPosts().stream()
                .filter(post -> query.isEmpty()
                        || contains(post.getTitle(), query)
                        || contains(post.getSummary(), query)
                        || contains(post.getContent(), query)
                        || contains(post.getTags(), query))
                .map(this::postView).toList();
        model.put("posts", page(posts, 1, 10, basePath, basePath + "/page/"));
        model.put("keyword", keyword == null ? "" : keyword);
        PageResult<Map<String, Object>> result = (PageResult<Map<String, Object>>) model.get("posts");
        if (!result.items.isEmpty()) model.put("post", result.items.get(0));
        return model;
    }

    public Map<String, Object> singlePage(BlogTheme theme, Locale locale, String basePath, Post source) {
        Map<String, Object> model = base(theme, locale, basePath);
        model.put("singlePage", pageView(source));
        model.put("post", postView(source));
        return model;
    }

    public Map<String, Object> singlePage(BlogTheme theme, Locale locale, String basePath, SinglePage source) {
        Map<String, Object> model = base(theme, locale, basePath);
        model.put("singlePage", pageView(source));
        model.put("page", pageView(source));
        model.put("haloCommentEnabled", source.isAllowComment()
                && !"false".equalsIgnoreCase(siteConfigService.get().getOrDefault("commentEnabled", "true")));
        return model;
    }

    /**
     * 主题没有 page_about/page_home/page_message 模板时，用通用 page 模板兜底。
     * 生成一个最小的 singlePage 形状，避免页面因缺少模板直接返回“主题渲染失败”。
     */
    public Map<String, Object> virtualPage(BlogTheme theme, Locale locale, String basePath,
                                           String title, String markdown) {
        Map<String, Object> model = base(theme, locale, basePath);
        String raw = markdown == null ? "" : markdown;
        String owner = siteConfigService.get().getOrDefault("siteName", "站长");
        Instant now = Instant.now();
        String excerpt = plain(raw);
        if (excerpt.length() > 180) excerpt = excerpt.substring(0, 180) + "…";
        Map<String, Object> page = mapOf(
                "metadata", mapOf("name", "page-virtual", "creationTimestamp", now),
                "spec", mapOf(
                        "title", title == null ? "" : title,
                        "slug", "virtual",
                        "template", "page.html",
                        "visible", "PUBLIC",
                        "owner", owner,
                        "publishTime", now,
                        "allowComment", false,
                        "excerpt", mapOf("raw", excerpt, "html", excerpt)
                ),
                "status", mapOf(
                        "permalink", basePath == null ? "" : basePath,
                        "excerpt", excerpt
                ),
                "owner", mapOf("displayName", owner, "avatar", siteConfigService.get().getOrDefault("avatar", ""),
                        "permalink", "/author/" + owner),
                "stats", mapOf("visit", 0, "upvote", 0, "comment", 0, "favorite", 0),
                "content", mapOf(
                        "content", markdownService.render(raw),
                        "raw", raw
                )
        );
        model.put("singlePage", page);
        model.put("page", page);
        model.put("post", page);
        model.put("haloCommentEnabled", false);
        return model;
    }

    public Map<String, Object> moments(BlogTheme theme, Locale locale, String basePath, int page, int size) {
        Map<String, Object> model = base(theme, locale, basePath);
        model.put("moments", momentPage(page, size));
        model.put("title", "瞬间");
        return model;
    }

    public Map<String, Object> photos(BlogTheme theme, Locale locale, String basePath,
                                      int page, int size, String group) {
        Map<String, Object> model = base(theme, locale, basePath);
        model.put("photos", photoPage(page, size, group));
        model.put("groups", photoGroups());
        model.put("title", "相册");
        return model;
    }

    public Map<String, Object> links(BlogTheme theme, Locale locale, String basePath, String group) {
        Map<String, Object> model = base(theme, locale, basePath);
        List<Map<String, Object>> flat = linkList();
        List<Map<String, Object>> groups = linkGroups();
        if (group != null && !group.isBlank()) {
            flat = flat.stream().filter(link -> group.equals(
                            stringValue(((Map<?, ?>) link.get("spec")).get("groupName"))))
                    .toList();
            groups = groups.stream().filter(item -> group.equals(stringValue(((Map<?, ?>) item.get("metadata")).get("name"))))
                    .toList();
        }
        model.put("links", flat);
        model.put("groups", groups);
        model.put("group", group);
        model.put("linksTitle", "友链");
        return model;
    }

    private Map<String, Object> themeObject(BlogTheme theme, Map<String, String> config) {
        Map<String, Object> themeObject = new LinkedHashMap<>();
        themeObject.put("metadata", mapOf(
                "name", theme == null ? "" : theme.getId(),
                "labels", Map.of(),
                "annotations", Map.of()
        ));
        themeObject.put("spec", mapOf(
                "displayName", theme == null ? "Mochi" : theme.getName(),
                "version", theme == null ? "" : theme.getVersion(),
                "author", mapOf("name", theme == null ? "" : theme.getAuthor(),
                        "website", theme == null ? "" : theme.getAuthorUrl()),
                "description", theme == null ? "" : theme.getDescription(),
                "logo", theme == null ? "" : theme.getLogoUrl()
        ));
        themeObject.put("id", theme == null ? "" : theme.getId());
        themeObject.put("name", theme == null ? "Mochi" : theme.getName());
        themeObject.put("displayName", theme == null ? "Mochi" : theme.getName());
        themeObject.put("version", theme == null ? "" : theme.getVersion());
        themeObject.put("author", theme == null ? "" : theme.getAuthor());
        themeObject.put("description", theme == null ? "" : theme.getDescription());
        themeObject.put("logo", theme == null ? "" : theme.getLogoUrl());
        themeObject.put("config", themeConfig(theme));
        themeObject.put("settings", themeService.readSettings(theme));
        themeObject.put("favicon", config.getOrDefault("logo", ""));
        return themeObject;
    }

    private Map<String, Object> themeConfig(BlogTheme theme) {
        Map<String, Object> config = themeService.readSettings(theme);
        Map<String, Object> grouped = safeMap();
        for (ThemeGroup group : themeService.groupsOf(theme)) {
            Map<String, Object> values = safeMap();
            for (ThemeSection section : group.sections()) {
                for (ThemeField field : section.fields()) {
                    List<String> path = field.path() == null || field.path().isEmpty()
                            ? List.of(group.key(), localFieldName(field.name(), group.key()))
                            : field.path();
                    List<String> relative = path.size() > 1 && group.key().equals(path.get(0))
                            ? path.subList(1, path.size())
                            : List.of(localFieldName(field.name(), group.key()));
                    putNested(values, relative,
                            normalizeJsonValue(field,
                                    config.getOrDefault(field.name(), field.defaultValue())));
                }
            }
            grouped.put(group.key(), values);
        }
        // 即使数据库里只有部分分组，也保留基础分组，避免主题访问 theme.config.basic 时报空。
        for (String key : List.of("basic", "header", "blog", "post", "home", "footer",
                "sidebar", "style", "background", "featured", "social", "category", "tag",
                "archive", "links", "feeds", "moments", "photos", "docs", "login")) {
            if (grouped.get(key) == null) grouped.put(key, safeMap());
        }
        return grouped;
    }

    private Object normalizeJsonValue(ThemeField field, Object value) {
        if (field == null || !"json".equals(field.type())) return value;
        Object defaultValue = field.defaultValue();
        if (!(value instanceof List<?> values) || !(defaultValue instanceof List<?> defaults)) {
            return value;
        }
        List<Object> normalized = new java.util.ArrayList<>();
        for (int i = 0; i < values.size(); i++) {
            Object entry = values.get(i);
            Object fallback = i < defaults.size() ? defaults.get(i) : null;
            if (entry instanceof Map<?, ?> entryMap && fallback instanceof Map<?, ?> fallbackMap) {
                Map<String, Object> merged = new java.util.LinkedHashMap<>(mapOf(fallbackMap));
                merged.putAll(mapOf(entryMap));
                normalized.add(merged);
            } else {
                normalized.add(entry);
            }
        }
        return normalized;
    }

    private Map<String, Object> mapOf(Map<?, ?> raw) {
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : raw.entrySet()) {
            map.put(String.valueOf(entry.getKey()), entry.getValue());
        }
        return map;
    }

    private String localFieldName(String name, String groupKey) {
        String prefix = groupKey == null ? "" : groupKey + "_";
        return name != null && name.startsWith(prefix) ? name.substring(prefix.length()) : name;
    }

    private void putNested(Map<String, Object> target, List<String> path, Object value) {
        if (path == null || path.isEmpty()) return;
        Map<String, Object> cursor = target;
        for (int i = 0; i < path.size() - 1; i++) {
            String key = path.get(i);
            Object existing = cursor.get(key);
            Map<String, Object> child;
            if (existing instanceof Map<?, ?> map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> typed = (Map<String, Object>) map;
                child = typed;
            } else {
                child = safeMap();
                cursor.put(key, child);
            }
            cursor = child;
        }
        cursor.put(path.get(path.size() - 1), value);
    }

    private Map<String, Object> siteObject(Map<String, String> config, List<Map<String, Object>> posts) {
        long visit = posts.stream().mapToLong(p -> number(p.get("stats"), "visit")).sum();
        long comment = posts.stream().mapToLong(p -> number(p.get("stats"), "comment")).sum();
        String siteUrl = config.getOrDefault("siteUrl", "").trim();
        if (siteUrl.isEmpty()) siteUrl = "http://localhost";
        return mapOf(
                "title", config.getOrDefault("siteName", "墨记"),
                "subtitle", config.getOrDefault("siteDesc", ""),
                "description", config.getOrDefault("siteDesc", ""),
                "logo", config.getOrDefault("logo", ""),
                "favicon", config.getOrDefault("logo", ""),
                "avatar", config.getOrDefault("avatar", ""),
                "url", siteUrl,
                "baseUrl", siteUrl,
                "language", "zh-CN",
                "locale", "zh_CN",
                "copyright", config.getOrDefault("footer", ""),
                "icp", config.getOrDefault("icp", ""),
                "policeRecord", config.getOrDefault("policeRecord", ""),
                "github", config.getOrDefault("github", ""),
                "email", config.getOrDefault("email", ""),
                "postCount", posts.size(),
                "visitCount", visit,
                "commentCount", comment,
                "version", version(),
                "comment", mapOf("enable", !"false".equalsIgnoreCase(config.getOrDefault("commentEnabled", "true"))),
                "routes", mapOf("archivesUri", "/archives", "tagsUri", "/tags", "categoriesUri", "/categories")
        );
    }

    private LocalDateTime localDateTime(Object value) {
        if (value instanceof LocalDateTime time) return time;
        if (value instanceof Instant time) return LocalDateTime.ofInstant(time, ZoneId.systemDefault());
        if (value instanceof java.util.Date date) {
            return LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
        }
        return LocalDateTime.now();
    }

    private Instant instant(LocalDateTime time) {
        return (time == null ? LocalDateTime.now() : time).atZone(ZoneId.systemDefault()).toInstant();
    }

    private String version() {
        if (appVersion != null && !appVersion.isBlank()) return appVersion;
        String manifest = getClass().getPackage().getImplementationVersion();
        return manifest == null || manifest.isBlank() ? "1.27.7" : manifest;
    }

    private Map<String, Object> primaryMenu() {
        List<Map<String, Object>> items = new ArrayList<>();
        for (NavigationService.NavItem nav : navigationService.list()) {
            if (Boolean.FALSE.equals(nav.visible())) continue;
            items.add(menuItem(nav.label(), nav.path(), Boolean.TRUE.equals(nav.newTab())));
        }
        return mapOf(
                "name", "primary",
                "spec", mapOf("displayName", "Primary"),
                "status", mapOf("permalink", "/"),
                "menuItems", items
        );
    }

    private Map<String, Object> menuItem(String label, String href, boolean newTab) {
        return mapOf(
                "metadata", mapOf("name", "menu-" + Integer.toHexString(href.hashCode())),
                "spec", mapOf("displayName", label, "target", newTab ? mapOf("value", "_blank") : null),
                "status", mapOf("displayName", label, "href", href),
                "children", List.of()
        );
    }

    private Object menuFinder(Map<String, Object> primary) {
        return new Object() {
            public Map<String, Object> getPrimary() {
                return primary;
            }

            public List<Map<String, Object>> getByNames(List<String> names) {
                if (names == null) return List.of();
                return names.contains(String.valueOf(primary.get("name"))) ? List.of(primary) : List.of();
            }
        };
    }

    private Object pluginFinder() {
        return new Object() {
            public boolean available(String name, String... ignored) {
                // 评论插件由本地运行时接管；搜索、瞬间等 Halo 插件暂不伪装成可用。
                return false;
            }
        };
    }

    private Object postFinder(List<Map<String, Object>> source) {
        return new Object() {
            public PageResult<Map<String, Object>> list(Map<String, Object> query) {
                int page = intValue(query == null ? null : query.get("page"), 1);
                int size = intValue(query == null ? null : query.get("size"), 10);
                String category = query == null ? null : stringValue(query.get("categoryName"));
                String tag = query == null ? null : stringValue(query.get("tag"));
                String keyword = query == null ? null : stringValue(query.get("keyword"));
                List<Map<String, Object>> filtered = source.stream()
                        .filter(post -> category == null || category.equalsIgnoreCase(stringValue(((Map<?, ?>) post.get("spec")).get("category"))))
                        .filter(post -> tag == null || containsTag(post, tag))
                        .filter(post -> keyword == null || keyword.isBlank()
                                || contains(stringValue(((Map<?, ?>) post.get("spec")).get("title")), keyword.toLowerCase(Locale.ROOT)))
                        .toList();
                return page(filtered, page, size, "", "/");
            }

            public PageResult<Map<String, Object>> list(int page, int size) {
                return list(Map.of("page", page, "size", size));
            }

            /** Chirpy 等主题使用 postFinder.archives(page, size)。 */
            public PageResult<Map<String, Object>> archives(Integer page, Integer size) {
                int p = page == null ? 1 : page;
                int s = size == null ? 0 : size;
                List<Map<String, Object>> years = archiveYears(source, null, null);
                return new PageResult<>(years, p, s, years.size(), "", "", 1);
            }

            public PageResult<Map<String, Object>> archives(int page, int size) {
                return archives(Integer.valueOf(page), Integer.valueOf(size));
            }

            /** Halo 主题常用 postFinder.listByCategory(page, size, name)。 */
            public PageResult<Map<String, Object>> listByCategory(Integer page, Integer size, String categoryName) {
                return listByCategory(page == null ? 1 : page, size == null ? 10 : size, categoryName);
            }

            public PageResult<Map<String, Object>> listByCategory(int page, int size, String categoryName) {
                List<Map<String, Object>> filtered = source.stream()
                        .filter(post -> matchesCategory(post, categoryName))
                        .toList();
                return page(filtered, page, size, "", "");
            }

            /** Halo 主题常用 postFinder.listByTag(page, size, name)。 */
            public PageResult<Map<String, Object>> listByTag(Integer page, Integer size, String tagName) {
                return listByTag(page == null ? 1 : page, size == null ? 10 : size, tagName);
            }

            public PageResult<Map<String, Object>> listByTag(int page, int size, String tagName) {
                List<Map<String, Object>> filtered = source.stream()
                        .filter(post -> containsTag(post, tagName))
                        .toList();
                return page(filtered, page, size, "", "");
            }

            public Map<String, Object> getByName(String name) {
                if (name == null || name.isBlank()) return null;
                return source.stream().filter(post -> {
                    Object metadata = post.get("metadata");
                    if (!(metadata instanceof Map<?, ?> meta)) return false;
                    String candidate = stringValue(meta.get("name"));
                    return name.equals(candidate) || name.equals(stringValue(meta.get("id")));
                }).findFirst().orElse(null);
            }

            public Cursor cursor(String name) {
                Long id = idFromName(name);
                return new Cursor(source, id);
            }
        };
    }

    private Object singlePageFinder() {
        return new Object() {
            public PageResult<Map<String, Object>> list(int page, int size) {
                var result = extensions.pages(page, size, false);
                List<Map<String, Object>> pages = result.records().stream()
                        .map(ThemeViewContextFactory.this::pageView).toList();
                return new PageResult<>(pages, result.page(), result.size(), result.total(),
                        null, null, Math.max(1, (int) Math.ceil(result.total() / (double) result.size())));
            }
        };
    }

    private Object tagFinder(List<Map<String, Object>> posts) {
        return new Object() {
            public List<Map<String, Object>> listAll() {
                return tagList(posts);
            }

            public PageResult<Map<String, Object>> list(int page, int size) {
                return page(tagList(posts), page, size, "/tags", "/tags/page/");
            }

            public Map<String, Object> getByName(String name) {
                return tagList(posts).stream()
                        .filter(tag -> name != null && name.equals(stringValue(
                                ((Map<?, ?>) tag.get("spec")).get("displayName"))))
                        .findFirst().orElse(null);
            }
        };
    }

    private List<Map<String, Object>> tagList(List<Map<String, Object>> posts) {
        Map<String, Integer> counts = tagCounts(posts);
        List<Map<String, Object>> tags = new ArrayList<>();
        counts.forEach((name, count) -> tags.add(tagView(name, count)));
        return tags;
    }

    private Object categoryFinder(List<Map<String, Object>> posts) {
        return new Object() {
            public List<Map<String, Object>> listAll() {
                return categoryList(posts);
            }

            public List<Map<String, Object>> listAsTree() {
                return categoryList(posts);
            }

            public PageResult<Map<String, Object>> list(int page, int size) {
                return page(categoryList(posts), page, size, "/categories", "/categories/page/");
            }

            public List<Map<String, Object>> getBreadcrumbs(String name) {
                return List.of(categoryView(name, countCategory(posts, name)));
            }
        };
    }

    private List<Map<String, Object>> categoryList(List<Map<String, Object>> posts) {
        Map<String, Integer> counts = categoryCounts(posts);
        List<CategoryView> roots = extensions.categoriesTree();
        if (roots.isEmpty()) {
            List<Map<String, Object>> categories = new ArrayList<>();
            counts.forEach((name, count) -> categories.add(categoryView(name, count)));
            return categories;
        }
        List<Map<String, Object>> categories = new ArrayList<>();
        for (CategoryView root : roots) {
            categories.add(categoryNode(root, counts));
        }
        return categories;
    }

    private Map<String, Object> categoryNode(CategoryView category, Map<String, Integer> counts) {
        Map<String, Object> item = categoryView(category.name(), counts.getOrDefault(category.name(), 0));
        List<Map<String, Object>> children = category.children().stream()
                .map(child -> categoryNode(child, counts)).toList();
        ((Map<String, Object>) item.get("spec")).put("children", children);
        item.put("children", children);
        return item;
    }

    private Object contributorFinder(Map<String, String> config) {
        return new Object() {
            public Map<String, Object> getContributor(String name) {
                return contributor(name, config);
            }
        };
    }

    private Object linkFinder() {
        return new Object() {
            public int count() {
                return linkList().size();
            }

            public List<Map<String, Object>> groupBy() {
                return linkGroups();
            }

            public List<Map<String, Object>> random(Integer count) {
                List<Map<String, Object>> links = new ArrayList<>(linkList());
                java.util.Collections.shuffle(links);
                int limit = count == null ? 10 : Math.max(0, count);
                return links.size() <= limit ? links : links.subList(0, limit);
            }
        };
    }

    private Object photoFinder() {
        return new Object() {
            public PageResult<Map<String, Object>> list(int page, int size) {
                return photoPage(page, size, null);
            }

            public PageResult<Map<String, Object>> list(int page, int size, String group) {
                return photoPage(page, size, group);
            }

            public List<Map<String, Object>> groupBy() {
                return photoGroups();
            }

            public List<Map<String, Object>> listAll() {
                return photoPage(1, Integer.MAX_VALUE, null).items;
            }
        };
    }

    private Object siteStatsFinder(List<Map<String, Object>> posts) {
        return new Object() {
            public Map<String, Object> getStats() {
                long visit = posts.stream().mapToLong(p -> number(p.get("stats"), "visit")).sum();
                long comment = posts.stream().mapToLong(p -> number(p.get("stats"), "comment")).sum();
                return mapOf(
                        "visit", visit,
                        "post", posts.size(),
                        "comment", comment,
                        "category", categoryCounts(posts).size(),
                        "title", "站点统计",
                        "visits", "访问",
                        "posts", "文章",
                        "comments", "评论",
                        "categories", "分类"
                );
            }
        };
    }

    private Object momentFinder() {
        return new Object() {
            public PageResult<Map<String, Object>> list(Map<String, Object> query) {
                int page = intValue(query == null ? null : query.get("page"), 1);
                int size = intValue(query == null ? null : query.get("size"), 10);
                return momentPage(page, size);
            }
        };
    }

    private PageResult<Map<String, Object>> momentPage(int page, int size) {
        var result = extensions.moments(page, size, false);
        List<Map<String, Object>> items = result.records().stream().map(this::momentView).toList();
        return new PageResult<>(items, result.page(), result.size(), result.total(),
                null, null, Math.max(1, (int) Math.ceil(result.total() / (double) result.size())));
    }

    private Map<String, Object> momentView(MomentView moment) {
        List<Map<String, Object>> media = moment.media().stream().map(item -> mapOf(
                "type", mapOf("name", String.valueOf(item.getOrDefault("type", "PHOTO")).toUpperCase()),
                "url", item.getOrDefault("url", ""),
                "cover", item.getOrDefault("cover", "")
        )).toList();
        List<String> tags = moment.tags() == null || moment.tags().isBlank() ? List.of()
                : java.util.Arrays.stream(moment.tags().split(",")).map(String::trim)
                .filter(s -> !s.isBlank()).toList();
        return mapOf(
                "metadata", mapOf("name", "moment-" + moment.id(),
                        "creationTimestamp", moment.createdAt()),
                "spec", mapOf(
                        "content", mapOf(
                                "html", markdownService.render(moment.content()),
                                "medium", media
                        ),
                        "tags", tags,
                        "creationTime", moment.createdAt(),
                        "top", moment.pinned()
                ),
                "stats", mapOf("upvote", moment.likeCount(),
                        "approvedComment", moment.commentCount()),
                "owner", mapOf(
                        "displayName", moment.authorName() == null ? "站长" : moment.authorName(),
                        "avatar", moment.authorAvatar() == null ? "" : moment.authorAvatar()
                )
        );
    }

    private PageResult<Map<String, Object>> photoPage(int page, int size, String group) {
        var result = extensions.photos(page, size, group);
        List<Map<String, Object>> items = result.records().stream().map(this::photoView).toList();
        return new PageResult<>(items, result.page(), result.size(), result.total(),
                null, null, Math.max(1, (int) Math.ceil(result.total() / (double) result.size())));
    }

    private Map<String, Object> photoView(PhotoView photo) {
        return mapOf(
                "metadata", mapOf("name", "photo-" + photo.id(),
                        "creationTimestamp", photo.createdAt()),
                "spec", mapOf(
                        "displayName", photo.title(),
                        "description", photo.description() == null ? "" : photo.description(),
                        "url", photo.url(),
                        "cover", photo.cover() == null || photo.cover().isBlank() ? photo.url() : photo.cover(),
                        "tag", photo.groupName() == null ? "" : photo.groupName()
                )
        );
    }

    private List<Map<String, Object>> photoGroups() {
        return extensions.photoGroups().stream().map(name -> mapOf(
                "metadata", mapOf("name", name),
                "spec", mapOf("displayName", name)
        )).toList();
    }

    private Object photoUrlObject() {
        return new Object() {
            public String list() {
                return "/photos";
            }

            public String list(String group) {
                return "/photos?group=" + uri(group);
            }

            public String detail(Map<String, Object> photo) {
                // 当前公开路由没有单独相册详情页，回到相册列表并按名称定位即可。
                Object metadata = photo == null ? null : photo.get("metadata");
                String name = metadata instanceof Map<?, ?> meta ? stringValue(meta.get("name")) : "";
                return name.isBlank() ? "/photos" : "/photos?photo=" + uri(name);
            }
        };
    }

    /** Halo 把 thumbnail 作为模板变量注入；没有缩略图服务时直接用原图地址。 */
    private Object thumbnailObject() {
        return new Object() {
            public String gen(String url) {
                return url == null ? "" : url;
            }

            public String gen(String url, String size) {
                return url == null ? "" : url;
            }
        };
    }

    private List<Map<String, Object>> linkList() {
        return extensions.links(false).stream().map(this::linkView).toList();
    }

    private List<Map<String, Object>> linkGroups() {
        Map<String, List<Map<String, Object>>> groups = new LinkedHashMap<>();
        for (Map<String, Object> link : linkList()) {
            String group = stringValue(((Map<?, ?>) link.get("spec")).get("groupName"));
            groups.computeIfAbsent(group == null || group.isBlank() ? "default" : group,
                    k -> new ArrayList<>()).add(link);
        }
        List<Map<String, Object>> result = new ArrayList<>();
        groups.forEach((name, links) -> result.add(mapOf(
                "metadata", mapOf("name", name),
                "spec", mapOf("displayName", name.equals("default") ? "" : name),
                "links", links
        )));
        return result;
    }

    private Map<String, Object> linkView(LinkView link) {
        String group = link.groupName() == null || link.groupName().isBlank() ? "default" : link.groupName();
        return mapOf(
                "metadata", mapOf("name", "link-" + link.id()),
                "spec", mapOf(
                        "displayName", link.name(),
                        "url", link.url(),
                        "logo", link.logo() == null ? "" : link.logo(),
                        "description", link.description() == null ? "" : link.description(),
                        "email", link.email() == null ? "" : link.email(),
                        "backlink", link.backlink() == null ? "" : link.backlink(),
                        "feedUrls", link.feedUrls() == null ? "" : link.feedUrls(),
                        "groupName", group
                )
        );
    }

    private Map<String, Object> contributor(String name, Map<String, String> config) {
        String display = name == null || name.isBlank() ? config.getOrDefault("siteName", "站长") : name;
        String match = display;
        User user = userRepository.findAll().stream()
                .filter(candidate -> match.equalsIgnoreCase(candidate.getUsername())
                        || match.equalsIgnoreCase(candidate.getNickname())
                        || match.equalsIgnoreCase(candidate.getEmail()))
                .findFirst().orElse(null);
        String avatar = user != null && user.getAvatar() != null && !user.getAvatar().isBlank()
                ? user.getAvatar() : config.getOrDefault("avatar", "");
        String bio = user != null && user.getBio() != null ? user.getBio() : config.getOrDefault("about", "");
        return mapOf(
                "name", display,
                "displayName", user == null ? display : (user.getNickname() == null || user.getNickname().isBlank()
                        ? user.getUsername() : user.getNickname()),
                "bio", bio == null ? "" : bio,
                "avatar", avatar,
                "permalink", "/author/" + display
        );
    }

    private Map<String, Object> postView(Post post) {
        String slug = post.getSlug() == null || post.getSlug().isBlank()
                ? String.valueOf(post.getId()) : post.getSlug();
        String title = post.getTitle() == null ? "" : post.getTitle();
        String excerpt = post.getSummary() == null || post.getSummary().isBlank()
                ? plain(post.getContent()) : post.getSummary();
        if (excerpt.length() > 180) excerpt = excerpt.substring(0, 180) + "…";
        Instant publishTime = instant(post.getCreatedAt());
        List<Map<String, Object>> categories = post.getCategory() == null || post.getCategory().isBlank()
                ? List.of()
                : java.util.Arrays.stream(post.getCategory().split(",")).map(String::trim)
                .filter(s -> !s.isEmpty()).map(name -> categoryView(name, 0)).toList();
        List<Map<String, Object>> tags = post.getTags() == null || post.getTags().isBlank()
                ? List.of() : java.util.Arrays.stream(post.getTags().split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).map(name -> tagView(name, 0)).toList();
        String authorName = post.getAuthorName() == null || post.getAuthorName().isBlank()
                ? siteConfigService.get().getOrDefault("siteName", "站长") : post.getAuthorName();
        return mapOf(
                "metadata", mapOf(
                        "name", "post-" + post.getId(),
                        "labels", Map.of(),
                        "annotations", Map.of(),
                        "deletionTimestamp", null
                ),
                "spec", mapOf(
                        "title", title,
                        "cover", post.getCover() == null ? "" : post.getCover(),
                        "publishTime", publishTime,
                        "pinned", post.isTop(),
                        "visible", "PUBLIC",
                        "publish", true,
                        "deleted", false,
                        "excerpt", mapOf("raw", excerpt, "html", excerpt),
                        "category", post.getCategory() == null ? "" : post.getCategory()
                ),
                "status", mapOf(
                        "permalink", "/post/" + slug,
                        "excerpt", excerpt,
                        "phase", "PUBLISHED",
                        "lastModifyTime", instant(post.getUpdatedAt()),
                        "hideFromList", false
                ),
                "owner", mapOf(
                        "displayName", authorName,
                        "permalink", "/author/" + authorName,
                        "avatar", post.getAuthorAvatar() == null ? "" : post.getAuthorAvatar()
                ),
                "contributors", List.of(mapOf(
                        "displayName", authorName,
                        "permalink", "/author/" + authorName,
                        "avatar", post.getAuthorAvatar() == null ? "" : post.getAuthorAvatar()
                )),
                "stats", mapOf(
                        "visit", post.getViews(),
                        "upvote", post.getLikeCount(),
                        "comment", post.getCommentCount(),
                        "favorite", post.getFavoriteCount()
                ),
                "categories", categories,
                "tags", tags,
                "content", mapOf(
                        "content", markdownService.render(post.getContent()),
                        "raw", post.getContent() == null ? "" : post.getContent()
                )
        );
    }

    private Map<String, Object> pageView(Post post) {
        Map<String, Object> page = postView(post);
        ((Map<String, Object>) page.get("metadata")).put("name", "page-" + post.getSlug());
        ((Map<String, Object>) page.get("status")).put("permalink", "/" + post.getSlug());
        ((Map<String, Object>) page.get("spec")).put("owner", post.getAuthorName());
        return page;
    }

    private Map<String, Object> pageView(PageView page) {
        String owner = siteConfigService.get().getOrDefault("siteName", "站长");
        return mapOf(
                "metadata", mapOf("name", "page-" + page.id(),
                        "creationTimestamp", instant(page.createdAt())),
                "spec", mapOf(
                        "title", page.title(),
                        "slug", page.slug(),
                        "template", page.template(),
                        "visible", "PUBLIC",
                        "owner", owner,
                        "publishTime", instant(page.createdAt()),
                        "allowComment", page.allowComment(),
                        "excerpt", mapOf("raw", page.summary() == null ? "" : page.summary(),
                                "html", page.summary() == null ? "" : page.summary())
                ),
                "status", mapOf(
                        "permalink", "/pages/" + page.slug(),
                        "excerpt", page.summary() == null ? "" : page.summary()
                ),
                "owner", mapOf("displayName", owner, "avatar", siteConfigService.get().getOrDefault("avatar", ""),
                        "permalink", "/author/" + owner),
                "stats", mapOf("visit", 0, "upvote", 0, "comment", 0, "favorite", 0),
                "content", mapOf(
                        "content", markdownService.render(page.content()),
                        "raw", page.content() == null ? "" : page.content()
                )
        );
    }

    private Map<String, Object> pageView(SinglePage page) {
        String owner = siteConfigService.get().getOrDefault("siteName", "站长");
        return mapOf(
                "metadata", mapOf("name", "page-" + page.getId(),
                        "creationTimestamp", instant(page.getCreatedAt())),
                "spec", mapOf(
                        "title", page.getTitle(),
                        "slug", page.getSlug(),
                        "template", page.getTemplate(),
                        "visible", "PUBLIC",
                        "owner", owner,
                        "publishTime", instant(page.getCreatedAt()),
                        "allowComment", page.isAllowComment(),
                        "excerpt", mapOf("raw", page.getSummary() == null ? "" : page.getSummary(),
                                "html", page.getSummary() == null ? "" : page.getSummary())
                ),
                "status", mapOf(
                        "permalink", "/pages/" + page.getSlug(),
                        "excerpt", page.getSummary() == null ? "" : page.getSummary()
                ),
                "owner", mapOf("displayName", owner, "avatar", siteConfigService.get().getOrDefault("avatar", ""),
                        "permalink", "/author/" + owner),
                "stats", mapOf("visit", 0, "upvote", 0, "comment", 0, "favorite", 0),
                "content", mapOf(
                        "content", markdownService.render(page.getContent()),
                        "raw", page.getContent() == null ? "" : page.getContent()
                )
        );
    }

    private Map<String, Object> tagView(String name, int count) {
        String cleaned = name == null ? "" : name.trim();
        return mapOf(
                "metadata", mapOf("name", "tag-" + cleaned),
                "spec", mapOf("displayName", cleaned, "slug", cleaned, "postCount", count),
                "postCount", count,
                "status", mapOf("permalink", "/tags/" + uri(cleaned))
        );
    }

    private Map<String, Object> categoryView(String name, int count) {
        String cleaned = name == null ? "" : name.trim();
        return mapOf(
                "metadata", mapOf("name", cleaned),
                "spec", mapOf("displayName", cleaned, "slug", cleaned, "postCount", count,
                        "description", ""),
                "postCount", count,
                "status", mapOf("permalink", "/categories/" + uri(cleaned))
        );
    }

    private List<Post> publishedPosts() {
        return postRepository.findAll().stream()
                .filter(post -> "PUBLISHED".equals(post.getStatus()))
                .sorted(Comparator.comparing(Post::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    private Map<String, Integer> tagCounts(List<Map<String, Object>> posts) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Map<String, Object> post : posts) {
            for (Map<String, Object> tag : (List<Map<String, Object>>) post.get("tags")) {
                String name = stringValue(((Map<?, ?>) tag.get("spec")).get("displayName"));
                counts.merge(name, 1, Integer::sum);
            }
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
    }

    private Map<String, Integer> categoryCounts(List<Map<String, Object>> posts) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Map<String, Object> post : posts) {
            for (Map<String, Object> category : (List<Map<String, Object>>) post.get("categories")) {
                String name = stringValue(((Map<?, ?>) category.get("spec")).get("displayName"));
                counts.merge(name, 1, Integer::sum);
            }
        }
        return counts;
    }

    private int countCategory(List<Map<String, Object>> posts, String name) {
        return categoryCounts(posts).getOrDefault(name, 0);
    }

    private Map<String, Object> placeholderPost(String title) {
        return mapOf(
                "metadata", mapOf("name", ""),
                "spec", mapOf("title", title == null ? "" : title),
                "status", mapOf("permalink", ""),
                "tags", List.of()
        );
    }

    private boolean containsTag(Map<String, Object> post, String tag) {
        if (tag == null || tag.isBlank()) return false;
        List<Map<String, Object>> tags = (List<Map<String, Object>>) post.get("tags");
        return tags.stream().anyMatch(item -> sameTerm(item, tag));
    }

    /** 分类既可能按显示名、也可能按 metadata.name（category-Java）传入。 */
    private boolean matchesCategory(Map<String, Object> post, String category) {
        if (category == null || category.isBlank()) return true;
        List<Map<String, Object>> categories = (List<Map<String, Object>>) post.get("categories");
        if (categories != null && categories.stream().anyMatch(item -> sameTerm(item, category))) {
            return true;
        }
        Object raw = ((Map<?, ?>) post.get("spec")).get("category");
        if (raw == null) return false;
        return java.util.Arrays.stream(String.valueOf(raw).split(","))
                .map(String::trim)
                .anyMatch(item -> item.equalsIgnoreCase(category) || ("category-" + item).equalsIgnoreCase(category));
    }

    private boolean sameTerm(Map<String, Object> object, String expected) {
        Object metadata = object.get("metadata");
        Object spec = object.get("spec");
        String name = metadata instanceof Map<?, ?> meta ? stringValue(meta.get("name")) : null;
        String display = spec instanceof Map<?, ?> specMap ? stringValue(specMap.get("displayName")) : null;
        String slug = spec instanceof Map<?, ?> slugMap ? stringValue(slugMap.get("slug")) : null;
        return expected.equalsIgnoreCase(name)
                || expected.equalsIgnoreCase(display)
                || expected.equalsIgnoreCase(slug)
                || name != null && name.equalsIgnoreCase("tag-" + expected)
                || name != null && name.equalsIgnoreCase("category-" + expected);
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private String plain(String value) {
        if (value == null) return "";
        return value.replaceAll("[#*_`>\\[\\]()~-]", " ").replaceAll("\\s+", " ").trim();
    }

    private String uri(String value) {
        return value == null ? "" : java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8);
    }

    private PageResult<Map<String, Object>> page(List<Map<String, Object>> items, int page, int size,
                                                 String basePath, String pagePrefix) {
        int safeSize = size <= 0 ? 10 : Math.min(size, 100);
        int safePage = Math.max(1, page);
        int total = items.size();
        int totalPages = Math.max(1, (int) Math.ceil(total / (double) safeSize));
        int from = Math.min((safePage - 1) * safeSize, total);
        int to = Math.min(from + safeSize, total);
        List<Map<String, Object>> pageItems = items.subList(from, to);
        String nextUrl = safePage < totalPages ? pagePrefix + (safePage + 1) : null;
        String prevUrl = safePage > 1 ? (safePage == 2 ? basePath : pagePrefix + (safePage - 1)) : null;
        return new PageResult<>(pageItems, safePage, safeSize, total, nextUrl, prevUrl, totalPages);
    }

    private Long idFromName(String name) {
        if (name == null) return null;
        String digits = name.replaceAll("[^0-9]", "");
        try { return digits.isBlank() ? null : Long.parseLong(digits); } catch (NumberFormatException e) { return null; }
    }

    private int intValue(Object value, int fallback) {
        if (value instanceof Number number) return number.intValue();
        try { return Integer.parseInt(String.valueOf(value)); } catch (Exception e) { return fallback; }
    }

    private long number(Object map, String key) {
        if (map instanceof Map<?, ?> m && m.get(key) instanceof Number n) return n.longValue();
        return 0L;
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    @SuppressWarnings("unchecked")
    private static <T> Map<String, T> mapOf(Object... pairs) {
        Map<String, T> map = (Map<String, T>) (Map<?, ?>) new SafeMap();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(String.valueOf(pairs[i]), (T) pairs[i + 1]);
        }
        return map;
    }

    /** 主题模板会访问未配置的可选字段；缺失键返回 null，而不是抛出 SpEL 属性不存在。 */
    private static Map<String, Object> safeMap() {
        return new SafeMap();
    }

    private static final class SafeMap extends LinkedHashMap<String, Object> {
        @Override
        public boolean containsKey(Object key) {
            return true;
        }
    }

    public static final class PageResult<T> implements Iterable<T> {
        public final List<T> items;
        public final int page;
        public final int size;
        public final long total;
        public final String nextUrl;
        public final String prevUrl;
        public final int totalPages;

        public PageResult(List<T> items, int page, int size, long total, String nextUrl,
                          String prevUrl, int totalPages) {
            this.items = items == null ? List.of() : items;
            this.page = page;
            this.size = size;
            this.total = total;
            this.nextUrl = nextUrl;
            this.prevUrl = prevUrl;
            this.totalPages = totalPages;
        }

        @Override
        public java.util.Iterator<T> iterator() {
            return items.iterator();
        }

        public boolean isFirst() { return page <= 1; }
        public boolean isLast() { return page >= totalPages; }
        public boolean isEmpty() { return items == null || items.isEmpty(); }
        public boolean hasPrevious() { return page > 1; }
        public boolean hasNext() { return page < totalPages; }
        public long totalElements() { return total; }
        public int totalPages() { return totalPages; }
    }

    public static final class Cursor {
        private final List<Map<String, Object>> posts;
        private final Long id;

        public Cursor(List<Map<String, Object>> posts, Long id) {
            this.posts = posts;
            this.id = id;
        }

        public boolean hasPrevious() { return index() > 0; }

        public boolean hasNext() { return index() >= 0 && index() < posts.size() - 1; }

        public Map<String, Object> getPrevious() {
            int index = index();
            return index > 0 ? posts.get(index - 1) : null;
        }

        public Map<String, Object> getNext() {
            int index = index();
            return index >= 0 && index < posts.size() - 1 ? posts.get(index + 1) : null;
        }

        private int index() {
            if (id == null) return -1;
            for (int i = 0; i < posts.size(); i++) {
                Object name = ((Map<?, ?>) posts.get(i).get("metadata")).get("name");
                if (String.valueOf(name).endsWith(String.valueOf(id))) return i;
            }
            return -1;
        }
    }
}
