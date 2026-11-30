package com.deek.blog.theme;

import com.deek.blog.common.BizException;
import com.deek.blog.entity.BlogTheme;
import com.deek.blog.entity.Post;
import com.deek.blog.repository.PostRepository;
import com.deek.blog.service.ExtensionService;
import com.deek.blog.service.ThemeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;
import java.util.Map;

/** 管理员预览：只渲染主题 HTML，不替换现有 Vue 前台路由。 */
@RestController
public class ThemePreviewController {

    private final ThemeService themeService;
    private final ThemeRuntimeService runtimeService;
    private final ThemeViewContextFactory contextFactory;
    private final ThemeHtmlRewriter htmlRewriter;
    private final PostRepository postRepository;
    private final ExtensionService extensions;

    public ThemePreviewController(ThemeService themeService, ThemeRuntimeService runtimeService,
                                  ThemeViewContextFactory contextFactory, ThemeHtmlRewriter htmlRewriter,
                                  PostRepository postRepository, ExtensionService extensions) {
        this.themeService = themeService;
        this.runtimeService = runtimeService;
        this.contextFactory = contextFactory;
        this.htmlRewriter = htmlRewriter;
        this.postRepository = postRepository;
        this.extensions = extensions;
    }

    @GetMapping({"/theme-preview/{id}", "/theme-preview/{id}/"})
    public ResponseEntity<String> home(@PathVariable String id,
                                       @RequestParam(defaultValue = "1") int page) {
        return render(id, "index", contextFactory.home(theme(id), Locale.SIMPLIFIED_CHINESE, base(id), page, 10));
    }

    @GetMapping({"/theme-preview/{id}/page/{page}", "/theme-preview/{id}/page/{page}/"})
    public ResponseEntity<String> homePage(@PathVariable String id, @PathVariable int page) {
        return home(id, page);
    }

    @GetMapping("/theme-preview/{id}/post/{identifier}")
    public ResponseEntity<String> post(@PathVariable String id, @PathVariable String identifier) {
        Post post = resolvePost(identifier);
        return render(id, "post", contextFactory.post(theme(id), Locale.SIMPLIFIED_CHINESE, base(id), post));
    }

    @GetMapping("/theme-preview/{id}/archives")
    public ResponseEntity<String> archives(@PathVariable String id) {
        return render(id, "archives", contextFactory.archives(theme(id), Locale.SIMPLIFIED_CHINESE, base(id)));
    }

    @GetMapping("/theme-preview/{id}/tags/{tag}")
    public ResponseEntity<String> tag(@PathVariable String id, @PathVariable String tag) {
        return render(id, "tag", contextFactory.tag(theme(id), Locale.SIMPLIFIED_CHINESE, base(id), tag));
    }

    @GetMapping("/theme-preview/{id}/tags")
    public ResponseEntity<String> tags(@PathVariable String id) {
        return render(id, "tags", contextFactory.base(theme(id), Locale.SIMPLIFIED_CHINESE, base(id)));
    }

    @GetMapping("/theme-preview/{id}/categories/{category}")
    public ResponseEntity<String> category(@PathVariable String id, @PathVariable String category) {
        return render(id, "category", contextFactory.category(theme(id), Locale.SIMPLIFIED_CHINESE, base(id), category));
    }

    @GetMapping("/theme-preview/{id}/categories")
    public ResponseEntity<String> categories(@PathVariable String id) {
        return render(id, "categories", contextFactory.base(theme(id), Locale.SIMPLIFIED_CHINESE, base(id)));
    }

    @GetMapping("/theme-preview/{id}/authors/{name}")
    public ResponseEntity<String> author(@PathVariable String id, @PathVariable String name) {
        return render(id, "author", contextFactory.author(theme(id), Locale.SIMPLIFIED_CHINESE, base(id), name));
    }

    @GetMapping("/theme-preview/{id}/search")
    public ResponseEntity<String> search(@PathVariable String id, @RequestParam(defaultValue = "") String keyword) {
        return render(id, "index", contextFactory.search(theme(id), Locale.SIMPLIFIED_CHINESE, base(id), keyword));
    }

    @GetMapping("/theme-preview/{id}/about")
    public ResponseEntity<String> about(@PathVariable String id) {
        Post post = postRepository.findFirstBySlugAndStatus("about", "PUBLISHED").orElse(null);
        if (post == null) return render(id, "page_about",
                contextFactory.base(theme(id), Locale.SIMPLIFIED_CHINESE, base(id)));
        return render(id, "page_about",
                contextFactory.singlePage(theme(id), Locale.SIMPLIFIED_CHINESE, base(id), post));
    }

    @GetMapping("/theme-preview/{id}/archives/{year}")
    public ResponseEntity<String> archivesYear(@PathVariable String id, @PathVariable Integer year) {
        return render(id, "archives", contextFactory.archives(theme(id), Locale.SIMPLIFIED_CHINESE, base(id), year, null));
    }

    @GetMapping("/theme-preview/{id}/archives/{year}/{month}")
    public ResponseEntity<String> archivesMonth(@PathVariable String id, @PathVariable Integer year,
                                                @PathVariable Integer month) {
        return render(id, "archives", contextFactory.archives(theme(id), Locale.SIMPLIFIED_CHINESE, base(id), year, month));
    }

    @GetMapping("/theme-preview/{id}/moments")
    public ResponseEntity<String> moments(@PathVariable String id,
                                          @RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "10") int size) {
        return render(id, "moments", contextFactory.moments(theme(id), Locale.SIMPLIFIED_CHINESE, base(id), page, size));
    }

    @GetMapping("/theme-preview/{id}/photos")
    public ResponseEntity<String> photos(@PathVariable String id,
                                         @RequestParam(defaultValue = "1") int page,
                                         @RequestParam(defaultValue = "40") int size,
                                         @RequestParam(required = false) String group) {
        return render(id, "photos", contextFactory.photos(theme(id), Locale.SIMPLIFIED_CHINESE, base(id), page, size, group));
    }

    @GetMapping("/theme-preview/{id}/links")
    public ResponseEntity<String> links(@PathVariable String id, @RequestParam(required = false) String group) {
        return render(id, "links", contextFactory.links(theme(id), Locale.SIMPLIFIED_CHINESE, base(id), group));
    }

    @GetMapping("/theme-preview/{id}/links/apply")
    public ResponseEntity<String> linkApply(@PathVariable String id) {
        return render(id, "links", contextFactory.links(theme(id), Locale.SIMPLIFIED_CHINESE, base(id), null));
    }

    @GetMapping("/theme-preview/{id}/pages/{slug}")
    public ResponseEntity<String> customPage(@PathVariable String id, @PathVariable String slug) {
        var source = extensions.requirePage(slug);
        return render(id, source.getTemplate(), contextFactory.singlePage(theme(id), Locale.SIMPLIFIED_CHINESE, base(id), source));
    }

    @GetMapping("/theme-preview/{id}/page_home")
    public ResponseEntity<String> pageHome(@PathVariable String id) {
        var item = extensions.pages(1, 100, false).records().stream()
                .filter(candidate -> "page_home.html".equals(candidate.template())).findFirst().orElse(null);
        if (item == null) return render(id, "page_home", contextFactory.base(theme(id), Locale.SIMPLIFIED_CHINESE, base(id)));
        return render(id, "page_home", contextFactory.singlePage(theme(id), Locale.SIMPLIFIED_CHINESE, base(id),
                extensions.requirePage(item.slug())));
    }

    @GetMapping("/theme-preview/{id}/page_message")
    public ResponseEntity<String> pageMessage(@PathVariable String id) {
        var item = extensions.pages(1, 100, false).records().stream()
                .filter(candidate -> "page_message.html".equals(candidate.template())).findFirst().orElse(null);
        if (item == null) return render(id, "page_message", contextFactory.base(theme(id), Locale.SIMPLIFIED_CHINESE, base(id)));
        return render(id, "page_message", contextFactory.singlePage(theme(id), Locale.SIMPLIFIED_CHINESE, base(id),
                extensions.requirePage(item.slug())));
    }

    @GetMapping("/theme-preview/{id}/page/{page}/{slug}")
    public ResponseEntity<String> page(@PathVariable String id, @PathVariable int page,
                                       @PathVariable String slug) {
        Post post = postRepository.findFirstBySlugAndStatus(slug, "PUBLISHED").orElse(null);
        if (post == null) return ResponseEntity.notFound().build();
        return render(id, "page", contextFactory.singlePage(theme(id), Locale.SIMPLIFIED_CHINESE, base(id), post));
    }

    private BlogTheme theme(String id) {
        return themeService.theme(id);
    }

    private String base(String id) {
        return "/theme-preview/" + id;
    }

    private Post resolvePost(String identifier) {
        Post post = postRepository.findFirstBySlugAndStatus(identifier, "PUBLISHED").orElse(null);
        if (post == null) {
            try {
                post = postRepository.findById(Long.parseLong(identifier)).orElse(null);
            } catch (NumberFormatException ignored) {
                // slug 与 id 都匹配不到时按 404 处理
            }
        }
        if (post == null || !"PUBLISHED".equals(post.getStatus())) {
            throw BizException.notFound("文章不存在");
        }
        return post;
    }

    private ResponseEntity<String> render(String id, String template, Map<String, Object> model) {
        try {
            BlogTheme theme = theme(id);
            String html = runtimeService.render(theme, template, model, Locale.SIMPLIFIED_CHINESE);
            html = htmlRewriter.rewrite(html, id);
            return ResponseEntity.ok().contentType(new MediaType("text", "html", java.nio.charset.StandardCharsets.UTF_8))
                    .body(html);
        } catch (BizException e) {
            return ResponseEntity.badRequest().contentType(MediaType.TEXT_HTML).body(error(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().contentType(MediaType.TEXT_HTML).body(error(e.getMessage()));
        }
    }

    private String error(String message) {
        return "<!doctype html><html><body style=\"font-family:system-ui;padding:40px;background:#f7f7f7\">"
                + "<h1>主题渲染失败</h1><p style=\"color:#666\">" + escape(message) + "</p>"
                + "<p><a href=\"/admin/themes\">返回主题管理</a></p></body></html>";
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
