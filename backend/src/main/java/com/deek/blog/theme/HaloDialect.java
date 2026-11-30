package com.deek.blog.theme;

import org.thymeleaf.context.IExpressionContext;
import org.thymeleaf.context.ITemplateContext;
import org.thymeleaf.dialect.AbstractProcessorDialect;
import org.thymeleaf.dialect.IExpressionObjectDialect;
import org.thymeleaf.expression.IExpressionObjectFactory;
import org.thymeleaf.model.IProcessableElementTag;
import org.thymeleaf.processor.IProcessor;
import org.thymeleaf.processor.element.AbstractElementTagProcessor;
import org.thymeleaf.processor.element.IElementTagStructureHandler;
import org.thymeleaf.templatemode.TemplateMode;

import java.util.LinkedHashSet;
import java.util.Set;

/** 只实现主题里真正出现的高频 Halo 标签，未知标签不会阻止页面渲染。 */
public final class HaloDialect extends AbstractProcessorDialect implements IExpressionObjectDialect {

    private static final String PREFIX = "halo";
    private final String themeId;

    public HaloDialect(String themeId) {
        super("Halo", PREFIX, 1000);
        this.themeId = themeId;
    }

    @Override
    public Set<IProcessor> getProcessors(String dialectPrefix) {
        Set<IProcessor> processors = new LinkedHashSet<>();
        processors.add(new HaloFooterProcessor(dialectPrefix));
        processors.add(new HaloCommentProcessor(dialectPrefix));
        return processors;
    }

    @Override
    public IExpressionObjectFactory getExpressionObjectFactory() {
        return new IExpressionObjectFactory() {
            @Override
            public Set<String> getAllExpressionObjectNames() {
                return Set.of("theme", "sets", "annotations", "dates", "thumbnail");
            }

            @Override
            public Object buildObject(IExpressionContext context, String expressionObjectName) {
                if ("dates".equals(expressionObjectName)) {
                    return new ThemeDates(context.getLocale());
                }
                if ("thumbnail".equals(expressionObjectName)) {
                    return new Object() {
                        public String gen(String url) {
                            return url == null ? "" : url;
                        }

                        public String gen(String url, String size) {
                            return url == null ? "" : url;
                        }
                    };
                }
                if ("sets".equals(expressionObjectName)) {
                    return new Object() {
                        public boolean isEmpty(java.util.Collection<?> value) {
                            return value == null || value.isEmpty();
                        }

                        public int size(java.util.Collection<?> value) {
                            return value == null ? 0 : value.size();
                        }

                        public boolean contains(java.util.Collection<?> value, Object item) {
                            return value != null && value.contains(item);
                        }
                    };
                }
                if ("annotations".equals(expressionObjectName)) {
                    return new Object() {
                        public Object get(Object target, String key) {
                            return null;
                        }

                        public Object getOrDefault(Object target, String key, Object fallback) {
                            return fallback;
                        }
                    };
                }
                if (!"theme".equals(expressionObjectName)) return null;
                return new Object() {
                    public String assets(String path) {
                        String clean = path == null ? "" : path.trim();
                        if (clean.isEmpty()) return "/themes/" + themeId + "/assets";
                        if (!clean.startsWith("/")) clean = "/" + clean;
                        return "/themes/" + themeId + "/assets" + clean;
                    }
                };
            }

            @Override
            public boolean isCacheable(String expressionObjectName) {
                return true;
            }
        };
    }

    private static final class HaloFooterProcessor extends AbstractElementTagProcessor {
        private HaloFooterProcessor(String prefix) {
            super(TemplateMode.HTML, prefix, "footer", true, null, false, 1000);
        }

        @Override
        protected void doProcess(ITemplateContext context, IProcessableElementTag tag,
                                 IElementTagStructureHandler handler) {
            // Mochi 自己已经渲染了页脚；Halo 的 footer 标签在此为空，避免重复页脚。
            handler.removeElement();
        }
    }

    private static final class HaloCommentProcessor extends AbstractElementTagProcessor {
        private HaloCommentProcessor(String prefix) {
            super(TemplateMode.HTML, prefix, "comment", true, null, false, 1000);
        }

        @Override
        protected void doProcess(ITemplateContext context, IProcessableElementTag tag,
                                 IElementTagStructureHandler handler) {
            String name = tag.getAttributeValue("name");
            String kind = tag.getAttributeValue("kind");
            String escapedName = name == null ? "" : name.replace("&", "&amp").replace("\"", "&quot;");
            String escapedKind = kind == null ? "Post" : kind.replace("&", "&amp").replace("\"", "&quot");
            handler.replaceWith("""
                    <link rel="stylesheet" href="/theme-runtime/comments.css" />
                    <div class="halo-comment-runtime" data-halo-comment data-kind="%s" data-name="%s">
                      <p class="halo-comment-loading">正在加载评论…</p>
                    </div>
                    <script src="/theme-runtime/comments.js" defer></script>
                    """.formatted(escapedKind, escapedName), false);
        }
    }
}
