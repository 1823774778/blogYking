package com.deek.blog.theme;

import com.deek.blog.common.BizException;
import com.deek.blog.entity.BlogTheme;
import com.deek.blog.service.ThemeService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

/** 主题静态资源走独立路由，避免和 Vue 的 /assets 构建产物冲突。 */
@RestController
public class ThemeAssetController {

    private final ThemeService themeService;
    private final ThemeRuntimeService runtimeService;

    public ThemeAssetController(ThemeService themeService, ThemeRuntimeService runtimeService) {
        this.themeService = themeService;
        this.runtimeService = runtimeService;
    }

    @GetMapping("/themes/{id}/assets/**")
    public ResponseEntity<Resource> asset(@PathVariable String id, HttpServletRequest request) {
        try {
            BlogTheme theme = themeService.theme(id);
            Path root = runtimeService.assetRoot(theme);
            if (root == null) return ResponseEntity.notFound().build();
            String uri = request.getRequestURI();
            String marker = "/assets/";
            int index = uri.indexOf(marker);
            if (index < 0) return ResponseEntity.notFound().build();
            String raw = uri.substring(index + marker.length());
            String decoded = URLDecoder.decode(raw, StandardCharsets.UTF_8);
            if (decoded.contains("..") || decoded.contains("\\") || decoded.startsWith("/")) {
                return ResponseEntity.notFound().build();
            }
            Path file = root.resolve(decoded).normalize();
            if (!file.startsWith(root) || !Files.isRegularFile(file) || Files.isDirectory(file)) {
                return ResponseEntity.notFound().build();
            }
            MediaType type = MediaTypeFactory.getMediaType(file.getFileName().toString())
                    .orElse(MediaType.APPLICATION_OCTET_STREAM);
            return ResponseEntity.ok()
                    .contentType(type)
                    .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                    .body(new FileSystemResource(file));
        } catch (BizException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }
}
