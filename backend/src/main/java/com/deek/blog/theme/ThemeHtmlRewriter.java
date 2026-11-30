package com.deek.blog.theme;

import org.springframework.stereotype.Component;

/** Halo 主题常写 @{/assets/...}，渲染后统一指向主题自己的资源目录。 */
@Component
public class ThemeHtmlRewriter {

    public String rewrite(String html, String themeId) {
        if (html == null || html.isBlank() || themeId == null || themeId.isBlank()) return html;
        String prefix = "/themes/" + themeId + "/assets/";
        String result = html
                .replace("\"/assets/", "\"" + prefix)
                .replace("'/assets/", "'" + prefix)
                .replace("(/assets/", "(" + prefix)
                .replace("url(/assets/", "url(" + prefix)
                .replace("/themes/theme-mochi/assets/", prefix);
        if (!result.contains("/theme-runtime/search-widget.js") && result.contains("</body>")) {
            result = result.replace("</body>",
                    "<script src=\"/theme-runtime/search-widget.js\" defer></script>"
                            + "<script src=\"/theme-runtime/link-apply.js\" defer></script>"
                            + "<script src=\"/theme-runtime/auth-compat.js\" defer></script></body>");
        }
        return result;
    }
}
