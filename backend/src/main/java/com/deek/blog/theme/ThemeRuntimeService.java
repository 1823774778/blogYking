package com.deek.blog.theme;

import com.deek.blog.common.BizException;
import com.deek.blog.entity.BlogTheme;
import com.deek.blog.service.ThemeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.thymeleaf.context.Context;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.extras.springsecurity6.dialect.SpringSecurityDialect;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.templateresolver.FileTemplateResolver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** 运行时按主题目录创建 Thymeleaf 引擎；模板目录变化后自动重建。 */
@Service
public class ThemeRuntimeService {

    private static final Logger log = LoggerFactory.getLogger(ThemeRuntimeService.class);

    private final ThemeService themeService;
    private final Map<String, EngineHolder> engines = new ConcurrentHashMap<>();
    private volatile SpringTemplateEngine fallbackEngine;

    public ThemeRuntimeService(ThemeService themeService) {
        this.themeService = themeService;
    }

    public String render(BlogTheme theme, String template, Map<String, Object> variables, java.util.Locale locale) {
        if (theme == null) throw new BizException("没有可用的主题");
        Path templates = templateRoot(theme);
        if (templates == null) throw new BizException("主题还没有 templates 目录");
        try {
            SpringTemplateEngine engine = engine(theme, templates).engine();
            org.thymeleaf.context.AbstractContext context = context(locale);
            context.setVariables(variables);
            return engine.process(template, context);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.warn("主题 {} 渲染 {} 失败", theme.getId(), template, e);
            throw new BizException("主题渲染失败：" + e.getMessage());
        }
    }

    /** 主题模板自身异常时，用类路径通用页接管，保证前台不返回“页面暂时不可用”。 */
    public String renderFallback(String template, Map<String, Object> variables, java.util.Locale locale) {
        String selected = hasFallbackTemplate(template) ? template : "error";
        try {
            SpringTemplateEngine engine = fallbackEngine();
            org.thymeleaf.context.AbstractContext context = context(locale);
            context.setVariables(variables);
            return engine.process(selected, context);
        } catch (Exception e) {
            log.error("通用兜底模板 {} 渲染失败", selected, e);
            throw new BizException("通用页面渲染失败：" + e.getMessage());
        }
    }

    public boolean hasFallbackTemplate(String name) {
        if (name == null || name.isBlank()) return false;
        ClassLoader loader = ThemeRuntimeService.class.getClassLoader();
        return loader.getResource("theme-fallback/" + name + ".html") != null;
    }

    private org.thymeleaf.context.AbstractContext context(java.util.Locale locale) {
        var attributes = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if (attributes instanceof org.springframework.web.context.request.ServletRequestAttributes servlet
                && servlet.getResponse() != null) {
            JakartaServletWebApplication application = JakartaServletWebApplication
                    .buildApplication(servlet.getRequest().getServletContext());
            // Halo 主题经常写 param.error.size() / #lists.toList(param.applied)，
            // Halo 的参数表在缺省时返回空数组；Servlet 原生返回 null，这里补成空数组。
            HttpServletRequest compatibleRequest = new EmptyParameterRequest(servlet.getRequest());
            return new WebContext(application.buildExchange(compatibleRequest, servlet.getResponse()), locale);
        }
        return new Context(locale);
    }

    private SpringTemplateEngine fallbackEngine() {
        SpringTemplateEngine current = fallbackEngine;
        if (current != null) return current;
        synchronized (this) {
            if (fallbackEngine != null) return fallbackEngine;
            ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
            resolver.setPrefix("theme-fallback/");
            resolver.setSuffix(".html");
            resolver.setTemplateMode(TemplateMode.HTML);
            resolver.setCharacterEncoding("UTF-8");
            resolver.setCacheable(false);
            resolver.setCheckExistence(true);
            resolver.setOrder(1);

            SpringTemplateEngine engine = new SpringTemplateEngine();
            engine.setTemplateResolver(resolver);
            engine.setEnableSpringELCompiler(false);
            engine.setAdditionalDialects(Set.of(new HaloDialect("fallback")));
            fallbackEngine = engine;
            return engine;
        }
    }

    public void invalidate(String themeId) {
        if (themeId == null || themeId.isBlank()) {
            engines.clear();
        } else {
            engines.remove(themeId);
        }
    }

    public Path templateRoot(BlogTheme theme) {
        Path root = themeService.themeRoot(theme);
        if (root == null) return null;
        Path templates = root.resolve("templates").toAbsolutePath().normalize();
        return Files.isRegularFile(templates.resolve("index.html")) ? templates : null;
    }

    public boolean hasTemplate(BlogTheme theme, String name) {
        Path root = templateRoot(theme);
        return root != null && Files.isRegularFile(root.resolve(name + ".html"));
    }

    public Path assetRoot(BlogTheme theme) {
        Path root = themeService.themeRoot(theme);
        if (root == null) return null;
        Path nested = root.resolve("templates").resolve("assets").toAbsolutePath().normalize();
        if (Files.isDirectory(nested)) return nested;
        Path direct = root.resolve("assets").toAbsolutePath().normalize();
        return Files.isDirectory(direct) ? direct : null;
    }

    private EngineHolder engine(BlogTheme theme, Path templates) throws IOException {
        long modified = Files.getLastModifiedTime(templates).toMillis();
        String key = theme.getId();
        EngineHolder current = engines.get(key);
        if (current != null && current.modified() == modified) return current;

        FileTemplateResolver resolver = new FileTemplateResolver();
        resolver.setPrefix(templates.toAbsolutePath().toString() + "/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCacheable(false);
        resolver.setCheckExistence(true);
        resolver.setOrder(1);

        ClassLoaderTemplateResolver fallback = new ClassLoaderTemplateResolver();
        fallback.setPrefix("theme-fallback/");
        fallback.setSuffix(".html");
        fallback.setTemplateMode(TemplateMode.HTML);
        fallback.setCharacterEncoding("UTF-8");
        fallback.setCacheable(false);
        fallback.setCheckExistence(true);
        fallback.setOrder(2);

        SpringTemplateEngine engine = new SpringTemplateEngine();
        Set<org.thymeleaf.templateresolver.ITemplateResolver> resolvers = new LinkedHashSet<>();
        resolvers.add(resolver);
        resolvers.add(fallback);
        engine.setTemplateResolvers(resolvers);
        engine.setEnableSpringELCompiler(false);
        engine.setTemplateEngineMessageSource(new ThemeMessageSource(
                themeService.themeRoot(theme).resolve("i18n")));
        engine.setAdditionalDialects(Set.of(new SpringSecurityDialect(), new HaloDialect(theme.getId())));

        EngineHolder holder = new EngineHolder(engine, modified);
        engines.put(key, holder);
        return holder;
    }

    private record EngineHolder(SpringTemplateEngine engine, long modified) {
    }

    private static class EmptyParameterRequest extends jakarta.servlet.http.HttpServletRequestWrapper {
        EmptyParameterRequest(HttpServletRequest request) {
            super(request);
        }

        @Override
        public String[] getParameterValues(String name) {
            String[] values = super.getParameterValues(name);
            return values == null ? new String[0] : values;
        }
    }
}
