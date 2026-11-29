package com.deek.blog.controller;

import com.deek.blog.common.ApiResponse;
import com.deek.blog.dto.ThemeDtos.ThemeDetail;
import com.deek.blog.dto.ThemeDtos.ThemeList;
import com.deek.blog.dto.ThemeDtos.ThemeSummary;
import com.deek.blog.service.ThemeService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/themes")
public class ThemeController {

    private final ThemeService themeService;

    public ThemeController(ThemeService themeService) {
        this.themeService = themeService;
    }

    @GetMapping
    public ApiResponse<ThemeList> list() {
        return ApiResponse.ok(themeService.list());
    }

    @GetMapping("/{id}")
    public ApiResponse<ThemeDetail> detail(@PathVariable String id) {
        return ApiResponse.ok(themeService.detail(id));
    }

    @PostMapping("/import")
    public ApiResponse<ThemeSummary> importTheme(@RequestPart("file") MultipartFile file) {
        return ApiResponse.ok(themeService.importPackage(file));
    }

    @PostMapping("/{id}/activate")
    public ApiResponse<ThemeSummary> activate(@PathVariable String id) {
        return ApiResponse.ok(themeService.activate(id));
    }

    @PutMapping("/{id}/settings")
    public ApiResponse<ThemeDetail> updateSettings(@PathVariable String id,
                                                    @RequestBody Map<String, Object> settings) {
        return ApiResponse.ok(themeService.updateSettings(id, settings));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable String id) {
        themeService.delete(id);
        return ApiResponse.ok();
    }
}
