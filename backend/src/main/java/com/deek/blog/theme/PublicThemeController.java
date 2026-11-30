package com.deek.blog.theme;

import com.deek.blog.common.BizException;
import com.deek.blog.entity.BlogTheme;
import com.deek.blog.dto.AuthDtos.UserView;
import com.deek.blog.dto.NotificationDtos.NotificationPageView;
import com.deek.blog.dto.PostDtos.PostView;
import com.deek.blog.entity.Post;
import com.deek.blog.entity.SinglePage;
import com.deek.blog.repository.PostRepository;
import com.deek.blog.security.SecurityUtils;
import com.deek.blog.service.AuthService;
import com.deek.blog.service.ExtensionService;
import com.deek.blog.service.NotificationService;
import com.deek.blog.service.PostService;
import com.deek.blog.service.SiteConfigService;
import com.deek.blog.service.ThemeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 公开前台只由主题模板渲染，Vue 仅保留在 /admin。 */
@RestController
public class PublicThemeController {

    private static final Logger log = LoggerFactory.getLogger(PublicThemeController.class);

    private final ThemeService themeService;
    private final ThemeRuntimeService runtimeService;
    private final ThemeViewContextFactory contextFactory;
    private final ThemeHtmlRewriter htmlRewriter;
    private final PostRepository postRepository;
    private final ExtensionService extensions;
    private final AuthService authService;
    private final PostService postService;
    private final NotificationService notificationService;
    private final SiteConfigService siteConfigService;

    public PublicThemeController(ThemeService themeService, ThemeRuntimeService runtimeService,
                                 ThemeViewContextFactory contextFactory, ThemeHtmlRewriter htmlRewriter,
                                 PostRepository postRepository, ExtensionService extensions,
                                 AuthService authService, PostService postService,
                                 NotificationService notificationService, SiteConfigService siteConfigService) {
        this.themeService = themeService;
        this.runtimeService = runtimeService;
        this.contextFactory = contextFactory;
        this.htmlRewriter = htmlRewriter;
        this.postRepository = postRepository;
        this.extensions = extensions;
        this.authService = authService;
        this.postService = postService;
        this.notificationService = notificationService;
        this.siteConfigService = siteConfigService;
    }

    @GetMapping({"/", "/page/{page}"})
    public ResponseEntity<String> home(@PathVariable(required = false) Integer page) {
        return render("index", contextFactory.home(active(), Locale.SIMPLIFIED_CHINESE, "", page == null ? 1 : page, 10));
    }

    @GetMapping("/post/{identifier}")
    public ResponseEntity<String> post(@PathVariable String identifier) {
        Post post = resolvePost(identifier);
        return render("post", contextFactory.post(active(), Locale.SIMPLIFIED_CHINESE, "", post));
    }

    @GetMapping("/archives")
    public ResponseEntity<String> archives() {
        return render("archives", contextFactory.archives(active(), Locale.SIMPLIFIED_CHINESE, ""));
    }

    @GetMapping("/archives/{year}")
    public ResponseEntity<String> archivesYear(@PathVariable Integer year) {
        return render("archives", contextFactory.archives(active(), Locale.SIMPLIFIED_CHINESE, "", year, null));
    }

    @GetMapping("/archives/{year}/{month}")
    public ResponseEntity<String> archivesMonth(@PathVariable Integer year, @PathVariable Integer month) {
        return render("archives", contextFactory.archives(active(), Locale.SIMPLIFIED_CHINESE, "", year, month));
    }

    @GetMapping("/moments")
    public ResponseEntity<String> moments(@RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "10") int size) {
        return render("moments", contextFactory.moments(active(), Locale.SIMPLIFIED_CHINESE, "", page, size));
    }

    @GetMapping("/photos")
    public ResponseEntity<String> photos(@RequestParam(defaultValue = "1") int page,
                                         @RequestParam(defaultValue = "40") int size,
                                         @RequestParam(required = false) String group) {
        return render("photos", contextFactory.photos(active(), Locale.SIMPLIFIED_CHINESE, "", page, size, group));
    }

    @GetMapping("/links")
    public ResponseEntity<String> links(@RequestParam(required = false) String group) {
        return render("links", contextFactory.links(active(), Locale.SIMPLIFIED_CHINESE, "", group));
    }

    @GetMapping("/links/apply")
    public ResponseEntity<String> linkApply() {
        return render("links", contextFactory.links(active(), Locale.SIMPLIFIED_CHINESE, "", null));
    }

    @GetMapping({"/pages/{slug}", "/p/{slug}"})
    public ResponseEntity<String> page(@PathVariable String slug) {
        SinglePage page = extensions.requirePage(slug);
        return render(pageTemplate(page.getTemplate()),
                contextFactory.singlePage(active(), Locale.SIMPLIFIED_CHINESE, "", page));
    }

    @GetMapping("/page_home")
    public ResponseEntity<String> pageHome() {
        var item = extensions.pages(1, 100, false).records().stream()
                .filter(candidate -> "page_home.html".equals(candidate.template())).findFirst().orElse(null);
        Map<String, Object> model = item == null
                ? contextFactory.virtualPage(active(), Locale.SIMPLIFIED_CHINESE, "", "首页",
                        siteConfigService.get().getOrDefault("siteDescription", ""))
                : contextFactory.singlePage(active(), Locale.SIMPLIFIED_CHINESE, "",
                        extensions.requirePage(item.slug()));
        return render(pageTemplate("page_home"), model);
    }

    @GetMapping("/page_message")
    public ResponseEntity<String> pageMessage() {
        var item = extensions.pages(1, 100, false).records().stream()
                .filter(candidate -> "page_message.html".equals(candidate.template())).findFirst().orElse(null);
        Map<String, Object> model = item == null
                ? contextFactory.virtualPage(active(), Locale.SIMPLIFIED_CHINESE, "", "留言板",
                        "欢迎来到留言板，留下你的想法吧。")
                : contextFactory.singlePage(active(), Locale.SIMPLIFIED_CHINESE, "",
                        extensions.requirePage(item.slug()));
        return render(pageTemplate("page_message"), model);
    }

    @GetMapping("/console")
    public ResponseEntity<Void> console() {
        return ResponseEntity.status(302).header("Location", "/admin").build();
    }

    @GetMapping({"/tags", "/tags/{tag}"})
    public ResponseEntity<String> tags(@PathVariable(required = false) String tag) {
        return tag == null
                ? render("tags", contextFactory.base(active(), Locale.SIMPLIFIED_CHINESE, ""))
                : render("tag", contextFactory.tag(active(), Locale.SIMPLIFIED_CHINESE, "", tag));
    }

    @GetMapping({"/categories", "/categories/{category}"})
    public ResponseEntity<String> categories(@PathVariable(required = false) String category) {
        return category == null
                ? render("categories", contextFactory.base(active(), Locale.SIMPLIFIED_CHINESE, ""))
                : render("category", contextFactory.category(active(), Locale.SIMPLIFIED_CHINESE, "", category));
    }

    @GetMapping("/authors/{name}")
    public ResponseEntity<String> author(@PathVariable String name) {
        return render("author", contextFactory.author(active(), Locale.SIMPLIFIED_CHINESE, "", name));
    }

    @GetMapping("/search")
    public ResponseEntity<String> search(@RequestParam(defaultValue = "") String keyword) {
        return render("index", contextFactory.search(active(), Locale.SIMPLIFIED_CHINESE, "", keyword));
    }

    @GetMapping("/about")
    public ResponseEntity<String> about() {
        Post post = postRepository.findFirstBySlugAndStatus("about", "PUBLISHED").orElse(null);
        Map<String, Object> model = post == null
                ? contextFactory.virtualPage(active(), Locale.SIMPLIFIED_CHINESE, "", "关于本站",
                        siteConfigService.get().getOrDefault("about", ""))
                : contextFactory.singlePage(active(), Locale.SIMPLIFIED_CHINESE, "", post);
        return render(pageTemplate("page_about"), model);
    }


    @GetMapping({"/setup", "/setup/"})
    public ResponseEntity<String> setup() {
        return render("setup", contextFactory.base(active(), Locale.SIMPLIFIED_CHINESE, ""));
    }

    @GetMapping({"/login", "/login/"})
    public ResponseEntity<String> login() {
        Map<String, Object> model = authModel();
        model.put("emailFlowEnabled", emailFlowEnabled());
        return render("login", model);
    }

    @GetMapping({"/register", "/register/"})
    public ResponseEntity<String> register() {
        Map<String, Object> model = authModel();
        // Cosolar 的 signup.html 依赖 Halo 的表单 BindStatus，当前运行时没有 Spring MVC 表单绑定；
        // 主题没有自己的 register.html 时，交给通用回退页，避免注册入口 500。
        return render("register", model);
    }

    @GetMapping({"/forgot-password", "/forgot-password/"})
    public ResponseEntity<String> forgotPassword() {
        Map<String, Object> model = authModel();
        model.put("emailFlowEnabled", emailFlowEnabled());
        return render("forgot-password", model);
    }

    @GetMapping({"/reset-password", "/reset-password/"})
    public ResponseEntity<String> resetPassword() {
        return render("reset-password", authModel());
    }

    @GetMapping("/notifications")
    public ResponseEntity<String> notifications(@RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "all") String type,
                                                @RequestParam(defaultValue = "") String keyword) {
        String normalizedType = normalizeNotificationType(type);
        String normalizedKeyword = keyword == null ? "" : keyword.trim();
        if (normalizedKeyword.length() > 80) normalizedKeyword = normalizedKeyword.substring(0, 80);
        NotificationPageView view = notificationService.publicPage(page, 10, normalizedType, normalizedKeyword);
        Map<String, Object> model = contextFactory.base(active(), Locale.SIMPLIFIED_CHINESE, "");
        model.put("notifications", view);
        model.put("notificationType", normalizedType);
        model.put("notificationKeyword", normalizedKeyword);
        model.put("totalPages", Math.max(1, (int) Math.ceil(view.total() / 10.0)));
        return render("notifications", model);
    }

    @GetMapping({"/profile", "/uc"})
    public ResponseEntity<String> profile() {
        Long userId = SecurityUtils.currentUserId();
        if (userId == null) {
            return ResponseEntity.status(302).header("Location", "/login?redirect=/profile").body("");
        }
        UserView user = authService.me(userId);
        List<PostView> favorites = postService.myFavorites(userId);
        List<PostView> likes = postService.myLikes(userId);
        Map<String, Object> model = contextFactory.base(active(), Locale.SIMPLIFIED_CHINESE, "");
        model.put("user", user);
        model.put("favorites", favorites);
        model.put("likes", likes);
        return render("profile", model);
    }

    @GetMapping("/logout")
    public ResponseEntity<String> logout() {
        ResponseCookie cookie = ResponseCookie.from("blog_token", "")
                .httpOnly(true).sameSite("Lax").path("/").maxAge(0).build();
        return ResponseEntity.status(302)
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .header("Location", "/login?logout")
                .body("");
    }

    private Map<String, Object> authModel() {
        Map<String, Object> model = contextFactory.base(active(), Locale.SIMPLIFIED_CHINESE, "");
        Map<String, String> config = siteConfigService.get();
        boolean registrationOpen = !"false".equalsIgnoreCase(config.getOrDefault("registrationEnabled", "true"));
        boolean needEmailCode = !"false".equalsIgnoreCase(config.getOrDefault("registrationVerifyEmail", "true"));
        boolean needInvite = "true".equalsIgnoreCase(config.getOrDefault("registrationInviteEnabled", "false"));
        boolean needApproval = "true".equalsIgnoreCase(config.getOrDefault("registrationApproval", "false"));
        int minPassword = 6;
        try {
            minPassword = Math.min(64, Math.max(6,
                    Integer.parseInt(config.getOrDefault("registrationMinPasswordLength", "6"))));
        } catch (NumberFormatException ignored) {
        }
        model.put("authProvider", Map.of("spec", Map.of(
                "authenticationUrl", "/login",
                "method", "post",
                "rememberMeSupport", false
        )));
        model.put("fragmentTemplateName", "login_local");
        model.put("formAuthProviders", List.of());
        model.put("rememberMe", false);
        model.put("siteConfig", config);
        model.put("registrationOpen", registrationOpen);
        model.put("needEmailCode", needEmailCode);
        model.put("needInvite", needInvite);
        model.put("needApproval", needApproval);
        model.put("minPassword", minPassword);
        model.put("registrationNotice", config.getOrDefault("registrationNotice", ""));
        model.put("registrationClosedMessage", config.getOrDefault("registrationClosedMessage",
                "站长暂时关闭了新用户注册。你仍然可以登录已有账号，或稍后再来看看。"));
        model.put("registrationSuccessMessage", config.getOrDefault("registrationSuccessMessage", ""));
        return model;
    }

    private boolean emailFlowEnabled() {
        Map<String, String> config = siteConfigService.get();
        return !"false".equalsIgnoreCase(config.getOrDefault("registrationVerifyEmail", "true"))
                && !"false".equalsIgnoreCase(config.getOrDefault("passwordResetEnabled", "true"));
    }

    private String normalizeNotificationType(String type) {
        String normalized = type == null ? "" : type.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "INFO", "SYSTEM", "UPDATE" -> normalized;
            default -> "";
        };
    }

    private BlogTheme active() {
        BlogTheme theme = themeService.activeTheme();
        if (theme == null || runtimeService.templateRoot(theme) == null) {
            throw new BizException("当前没有可运行的主题");
        }
        return theme;
    }

    private Post resolvePost(String identifier) {
        Post post = postRepository.findFirstBySlugAndStatus(identifier, "PUBLISHED").orElse(null);
        if (post == null) {
            try {
                post = postRepository.findById(Long.parseLong(identifier)).orElse(null);
            } catch (NumberFormatException ignored) {
            }
        }
        if (post == null || !"PUBLISHED".equals(post.getStatus())) {
            throw BizException.notFound("文章不存在");
        }
        return post;
    }

    /** 主题没有某个特殊页面模板时，复用通用 page 模板；类路径还提供最终兜底。 */
    private String pageTemplate(String preferred) {
        BlogTheme theme = active();
        return runtimeService.hasTemplate(theme, preferred) ? preferred : "page";
    }

    private ResponseEntity<String> render(String template, Map<String, Object> model) {
        try {
            BlogTheme theme = active();
            String html = runtimeService.render(theme, template, model, Locale.SIMPLIFIED_CHINESE);
            html = htmlRewriter.rewrite(html, theme.getId());
            return ResponseEntity.ok().contentType(new MediaType("text", "html", StandardCharsets.UTF_8)).body(html);
        } catch (Exception e) {
            // 主题自身模板报错时，不再把通用错误页直接丢给访客；先尝试同名通用页，再退到通用错误页。
            try {
                BlogTheme theme = active();
                log.warn("主题 {} 渲染 {} 失败，已切换到通用兜底页：{}", theme.getId(), template, e.getMessage());
                Map<String, Object> fallbackModel = new java.util.LinkedHashMap<>(model);
                fallbackModel.put("fallbackMessage", "当前主题缺少或无法渲染此页面，已使用站点通用页面。");
                String html = runtimeService.renderFallback(template, fallbackModel, Locale.SIMPLIFIED_CHINESE);
                html = htmlRewriter.rewrite(html, theme.getId());
                return ResponseEntity.ok()
                        .contentType(new MediaType("text", "html", StandardCharsets.UTF_8))
                        .body(html);
            } catch (Exception fallbackError) {
                log.error("通用兜底页也渲染失败", fallbackError);
                return ResponseEntity.status(500)
                        .contentType(new MediaType("text", "html", StandardCharsets.UTF_8))
                        .body("<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"UTF-8\">"
                                + "<title>页面暂时不可用</title></head><body>"
                                + "<h1>页面暂时不可用</h1><p>站点正在维护，请稍后刷新，或联系站长。</p>"
                                + "<p><a href=\"/\">返回首页</a></p></body></html>");
            }
        }
    }
}
