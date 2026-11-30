package com.deek.blog.theme;

import com.deek.blog.dto.ThemeDtos.ThemeField;
import com.deek.blog.dto.ThemeDtos.ThemeGroup;
import com.deek.blog.dto.ThemeDtos.ThemeSection;
import com.deek.blog.entity.BlogTheme;
import com.deek.blog.entity.Post;
import com.deek.blog.entity.User;
import com.deek.blog.repository.CommentRepository;
import com.deek.blog.repository.PostRepository;
import com.deek.blog.repository.UserRepository;
import com.deek.blog.service.MarkdownService;
import com.deek.blog.service.NavigationService;
import com.deek.blog.service.SiteConfigService;
import com.deek.blog.service.ThemeService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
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

    public ThemeViewContextFactory(ThemeService themeService, SiteConfigService siteConfigService,
                                   NavigationService navigationService, PostRepository postRepository,
                                   UserRepository userRepository, CommentRepository commentRepository,
                                   MarkdownService markdownService) {
        this.themeService = themeService;
        this.siteConfigService = siteConfigService;
        this.navigationService = navigationService;
        this.postRepository = postRepository;
        this.userRepository = userRepository;
        this.commentRepository = commentRepository;
        this.markdownService = markdownService;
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
        model.put("momentFinder", emptyPageFinder());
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
        Map<String, Object> model = base(theme, locale, basePath);
        List<Map<String, Object>> all = publishedPosts().stream().map(this::postView).toList();
        Map<Integer, Map<Integer, List<Map<String, Object>>>> grouped = new LinkedHashMap<>();
        for (Map<String, Object> post : all) {
            Object value = ((Map<?, ?>) post.get("spec")).get("publishTime");
            LocalDateTime time = value instanceof LocalDateTime dt ? dt : LocalDateTime.now();
            grouped.computeIfAbsent(time.getYear(), k -> new LinkedHashMap<>())
                    .computeIfAbsent(time.getMonthValue(), k -> new ArrayList<>())
                    .add(post);
        }
        List<Map<String, Object>> years = new ArrayList<>();
        grouped.forEach((year, months) -> {
            List<Map<String, Object>> monthItems = new ArrayList<>();
            months.forEach((month, posts) -> monthItems.add(mapOf(
                    "month", month,
                    "posts", posts
            )));
            years.add(mapOf("year", year, "months", monthItems));
        });
        PageResult<Map<String, Object>> page = new PageResult<>(years, 1, 1, all.size(), basePath,
                basePath, 1);
        model.put("archives", page);
        return model;
    }

    public Map<String, Object> tag(BlogTheme theme, Locale locale, String basePath, String tag) {
        Map<String, Object> model = base(theme, locale, basePath);
        List<Map<String, Object>> posts = publishedPosts().stream()
                .map(this::postView)
                .filter(post -> containsTag(post, tag))
                .toList();
        model.put("tag", tagView(tag, posts.size()));
        model.put("posts", page(posts, 1, 10, basePath, basePath + "/page/"));
        return model;
    }

    public Map<String, Object> category(BlogTheme theme, Locale locale, String basePath, String category) {
        Map<String, Object> model = base(theme, locale, basePath);
        List<Map<String, Object>> posts = publishedPosts().stream()
                .filter(post -> category.equalsIgnoreCase(post.getCategory()))
                .map(this::postView).toList();
        model.put("category", categoryView(category, posts.size()));
        model.put("posts", page(posts, 1, 10, basePath, basePath + "/page/"));
        return model;
    }

    public Map<String, Object> author(BlogTheme theme, Locale locale, String basePath, String name) {
        Map<String, Object> model = base(theme, locale, basePath);
        Map<String, Object> author = contributor(name, siteConfigService.get());
        List<Map<String, Object>> posts = publishedPosts().stream()
                .filter(post -> name == null || name.equalsIgnoreCase(post.getAuthorName()))
                .map(this::postView).toList();
        model.put("author", author);
        model.put("posts", page(posts, 1, 10, basePath, basePath + "/page/"));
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
        return model;
    }

    public Map<String, Object> singlePage(BlogTheme theme, Locale locale, String basePath, Post source) {
        Map<String, Object> model = base(theme, locale, basePath);
        model.put("singlePage", pageView(source));
        model.put("post", postView(source));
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
                    String name = field.name();
                    String prefix = group.key() + "_";
                    String localName = name.startsWith(prefix) ? name.substring(prefix.length()) : name;
                    values.put(localName, config.getOrDefault(name, field.defaultValue()));
                }
            }
            grouped.put(group.key(), values);
        }
        // 即使数据库里只有部分分组，也保留基础分组，避免主题访问 theme.config.basic 时报空。
        for (String key : List.of("basic", "header", "blog", "post", "home", "footer")) {
            if (grouped.get(key) == null) grouped.put(key, safeMap());
        }
        return grouped;
    }

    private Map<String, Object> siteObject(Map<String, String> config, List<Map<String, Object>> posts) {
        long visit = posts.stream().mapToLong(p -> number(p.get("stats"), "visit")).sum();
        long comment = posts.stream().mapToLong(p -> number(p.get("stats"), "comment")).sum();
        return mapOf(
                "title", config.getOrDefault("siteName", "墨记"),
                "subtitle", config.getOrDefault("siteDesc", ""),
                "description", config.getOrDefault("siteDesc", ""),
                "logo", config.getOrDefault("logo", ""),
                "favicon", config.getOrDefault("logo", ""),
                "avatar", config.getOrDefault("avatar", ""),
                "url", config.getOrDefault("siteUrl", ""),
                "baseUrl", config.getOrDefault("siteUrl", ""),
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
                "version", "1.23.0",
                "comment", mapOf("enable", !"false".equalsIgnoreCase(config.getOrDefault("commentEnabled", "true"))),
                "routes", mapOf("archivesUri", "/archives", "tagsUri", "/tags", "categoriesUri", "/categories")
        );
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

            public Cursor cursor(String name) {
                Long id = idFromName(name);
                return new Cursor(source, id);
            }
        };
    }

    private Object singlePageFinder() {
        return new Object() {
            public PageResult<Map<String, Object>> list(int page, int size) {
                List<Map<String, Object>> pages = publishedPosts().stream()
                        .filter(post -> "about".equals(post.getSlug()))
                        .map(ThemeViewContextFactory.this::pageView)
                        .toList();
                return page(pages, page, size, "", "/page/");
            }
        };
    }

    private Object tagFinder(List<Map<String, Object>> posts) {
        return new Object() {
            public List<Map<String, Object>> listAll() {
                return tagList(posts);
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
            public List<Map<String, Object>> listAsTree() {
                return categoryList(posts);
            }

            public List<Map<String, Object>> getBreadcrumbs(String name) {
                return List.of(categoryView(name, countCategory(posts, name)));
            }
        };
    }

    private List<Map<String, Object>> categoryList(List<Map<String, Object>> posts) {
        Map<String, Integer> counts = categoryCounts(posts);
        List<Map<String, Object>> categories = new ArrayList<>();
        counts.forEach((name, count) -> categories.add(categoryView(name, count)));
        return categories;
    }

    private Object contributorFinder(Map<String, String> config) {
        return new Object() {
            public Map<String, Object> getContributor(String name) {
                return contributor(name, config);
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

    private Object emptyPageFinder() {
        return new Object() {
            public PageResult<Map<String, Object>> list(Map<String, Object> query) {
                return new PageResult<>(List.of(), 1, 10, 0, "", "", 1);
            }
        };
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
        LocalDateTime publishTime = post.getCreatedAt() == null ? LocalDateTime.now() : post.getCreatedAt();
        List<Map<String, Object>> categories = post.getCategory() == null || post.getCategory().isBlank()
                ? List.of() : List.of(categoryView(post.getCategory(), 0));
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
                        "category", post.getCategory() == null ? "" : post.getCategory()
                ),
                "status", mapOf(
                        "permalink", "/post/" + slug,
                        "excerpt", excerpt,
                        "phase", "PUBLISHED",
                        "hideFromList", false
                ),
                "owner", mapOf(
                        "displayName", authorName,
                        "permalink", "/author/" + authorName,
                        "avatar", post.getAuthorAvatar() == null ? "" : post.getAuthorAvatar()
                ),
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

    private boolean containsTag(Map<String, Object> post, String tag) {
        List<Map<String, Object>> tags = (List<Map<String, Object>>) post.get("tags");
        return tags.stream().anyMatch(item -> tag.equalsIgnoreCase(stringValue(((Map<?, ?>) item.get("spec")).get("displayName"))));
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

    public static final class PageResult<T> {
        public final List<T> items;
        public final int page;
        public final int size;
        public final long total;
        public final String nextUrl;
        public final String prevUrl;
        public final int totalPages;

        public PageResult(List<T> items, int page, int size, long total, String nextUrl,
                          String prevUrl, int totalPages) {
            this.items = items;
            this.page = page;
            this.size = size;
            this.total = total;
            this.nextUrl = nextUrl;
            this.prevUrl = prevUrl;
            this.totalPages = totalPages;
        }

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
