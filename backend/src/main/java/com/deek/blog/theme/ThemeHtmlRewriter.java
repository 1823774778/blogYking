package com.deek.blog.theme;

import org.springframework.stereotype.Component;

/** Halo 主题常写 @{/assets/...}，渲染后统一指向主题自己的资源目录。 */
@Component
public class ThemeHtmlRewriter {

    public String rewrite(String html, String themeId) {
        if (html == null || html.isBlank() || themeId == null || themeId.isBlank()) return html;
        String prefix = "/themes/" + themeId + "/assets/";
        return html
                .replace("\"/assets/", "\"" + prefix)
                .replace("'/assets/", "'" + prefix)
                .replace("(/assets/", "(" + prefix)
                .replace("url(/assets/", "url(" + prefix)
                .replace("/themes/theme-mochi/assets/", prefix);
    }
}
