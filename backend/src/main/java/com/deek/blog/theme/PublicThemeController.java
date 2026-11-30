package com.deek.blog.theme;

import com.deek.blog.common.BizException;
import com.deek.blog.entity.BlogTheme;
import com.deek.blog.entity.Post;
import com.deek.blog.entity.SinglePage;
import com.deek.blog.repository.PostRepository;
import com.deek.blog.service.ExtensionService;
import com.deek.blog.service.ThemeService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

/** 只有 app.public-renderer=theme 时才接管前台；默认保留 SPA。 */
@RestController
@ConditionalOnProperty(name = "app.public-renderer", havingValue = "theme")
public class PublicThemeController {

    private final ThemeService themeService;
    private final ThemeRuntimeService runtimeService;
    private final ThemeViewContextFactory contextFactory;
    private final ThemeHtmlRewriter htmlRewriter;
    private final PostRepository postRepository;
    private final ExtensionService extensions;

    public PublicThemeController(ThemeService themeService, ThemeRuntimeService runtimeService,
                                 ThemeViewContextFactory contextFactory, ThemeHtmlRewriter htmlRewriter,
                                 PostRepository postRepository, ExtensionService extensions) {
        this.themeService = themeService;
        this.runtimeService = runtimeService;
        this.contextFactory = contextFactory;
        this.htmlRewriter = htmlRewriter;
        this.postRepository = postRepository;
        this.extensions = extensions;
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
        return render(page.getTemplate(), contextFactory.singlePage(active(), Locale.SIMPLIFIED_CHINESE, "", page));
    }

    @GetMapping("/page_home")
    public ResponseEntity<String> pageHome() {
        var item = extensions.pages(1, 100, false).records().stream()
                .filter(candidate -> "page_home.html".equals(candidate.template())).findFirst().orElse(null);
        if (item == null) return render("page_home", contextFactory.base(active(), Locale.SIMPLIFIED_CHINESE, ""));
        return render("page_home", contextFactory.singlePage(active(), Locale.SIMPLIFIED_CHINESE, "",
                extensions.requirePage(item.slug())));
    }

    @GetMapping("/page_message")
    public ResponseEntity<String> pageMessage() {
        var item = extensions.pages(1, 100, false).records().stream()
                .filter(candidate -> "page_message.html".equals(candidate.template())).findFirst().orElse(null);
        if (item == null) return render("page_message", contextFactory.base(active(), Locale.SIMPLIFIED_CHINESE, ""));
        return render("page_message", contextFactory.singlePage(active(), Locale.SIMPLIFIED_CHINESE, "",
                extensions.requirePage(item.slug())));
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
        if (post == null) return render("page_about", contextFactory.base(active(), Locale.SIMPLIFIED_CHINESE, ""));
        return render("page_about", contextFactory.singlePage(active(), Locale.SIMPLIFIED_CHINESE, "", post));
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

    private ResponseEntity<String> render(String template, Map<String, Object> model) {
        try {
            BlogTheme theme = active();
            String html = runtimeService.render(theme, template, model, Locale.SIMPLIFIED_CHINESE);
            html = htmlRewriter.rewrite(html, theme.getId());
            return ResponseEntity.ok().contentType(new MediaType("text", "html", StandardCharsets.UTF_8)).body(html);
        } catch (Exception e) {
            // 主题模板个别标签不兼容时回到 Vue 前台，至少不让整站 500。
            return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(spaIndex());
        }
    }

    private String spaIndex() {
        try (InputStream in = new ClassPathResource("static/index.html").getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "<!doctype html><html><body><h1>页面暂时不可用</h1></body></html>";
        }
    }
}
