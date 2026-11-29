package com.deek.blog.controller;

import com.deek.blog.common.ApiResponse;
import com.deek.blog.service.SiteConfigService;
import com.deek.blog.service.ThemeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/meta")
public class MetaController {

    private final SiteConfigService siteConfigService;
    private final ThemeService themeService;

    public MetaController(SiteConfigService siteConfigService, ThemeService themeService) {
        this.siteConfigService = siteConfigService;
        this.themeService = themeService;
    }

    @GetMapping("/site")
    public ApiResponse<Map<String, Object>> site() {
        Map<String, Object> data = new LinkedHashMap<>(siteConfigService.publicConfig());
        data.put("theme", themeService.publicTheme());
        return ApiResponse.ok(data);
    }
}
