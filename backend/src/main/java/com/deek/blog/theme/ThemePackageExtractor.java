package com.deek.blog.theme;

import com.deek.blog.common.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 只解压主题运行时真正需要的目录。Halo 主题包不是可执行代码包，
 * 不把任意顶层文件写入运行目录，避免上传包把服务器文件系统当成解压目标。
 */
@Component
public class ThemePackageExtractor {

    private static final Logger log = LoggerFactory.getLogger(ThemePackageExtractor.class);
    private static final long MAX_EXTRACTED_BYTES = 64L * 1024 * 1024;
    private static final long MAX_SINGLE_BYTES = 20L * 1024 * 1024;
    private static final int MAX_ENTRIES = 4000;

    public void extract(Path packageZip, Path themeDir) {
        if (packageZip == null || !Files.isRegularFile(packageZip)) {
            throw new BizException("主题包文件不存在");
        }
        Path base = themeDir.toAbsolutePath().normalize();
        clearDirectory(base.resolve("templates"));
        clearDirectory(base.resolve("i18n"));
        clearDirectory(base.resolve("assets"));
        long total = 0;
        int count = 0;
        try (InputStream in = Files.newInputStream(packageZip);
             ZipInputStream zip = new ZipInputStream(in, StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory()) continue;
                count++;
                if (count > MAX_ENTRIES) throw new BizException("主题包文件数量过多");
                String relative = runtimePath(entry.getName());
                if (relative == null) continue;
                long size = entry.getSize();
                if (size > MAX_SINGLE_BYTES) throw new BizException("主题包中的单个模板或资源过大");
                Path target = base.resolve(relative).normalize();
                if (!target.startsWith(base)) throw new BizException("主题包路径不合法");
                Files.createDirectories(target.getParent());
                try (OutputStream out = Files.newOutputStream(target)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = zip.read(buffer)) != -1) {
                        total += read;
                        if (total > MAX_EXTRACTED_BYTES) throw new BizException("主题包解压后体积超过限制");
                        out.write(buffer, 0, read);
                    }
                }
            }
        } catch (BizException e) {
            throw e;
        } catch (IOException e) {
            log.warn("解压主题包失败: {}", e.getMessage());
            throw new BizException("主题包解压失败：" + e.getMessage());
        }
        if (!Files.isRegularFile(base.resolve("templates").resolve("index.html"))) {
            throw new BizException("主题包缺少 templates/index.html，无法作为运行时主题使用");
        }
    }

    public boolean hasTemplates(Path themeDir) {
        return themeDir != null && Files.isRegularFile(themeDir.resolve("templates").resolve("index.html"));
    }

    private String runtimePath(String rawName) {
        if (rawName == null) return null;
        String name = rawName.replace('\\', '/');
        if (name.startsWith("/") || name.contains("..")) return null;
        String lower = name.toLowerCase();
        if (lower.startsWith("templates/")) return name;
        if (lower.startsWith("assets/")) return name;
        if (lower.startsWith("i18n/")) return name;
        int templates = lower.indexOf("/templates/");
        if (templates >= 0) return name.substring(templates + 1);
        int assets = lower.indexOf("/assets/");
        if (assets >= 0) return name.substring(assets + 1);
        int i18n = lower.indexOf("/i18n/");
        if (i18n >= 0) return name.substring(i18n + 1);
        return null;
    }

    private void clearDirectory(Path dir) {
        if (!Files.exists(dir)) return;
        try (var walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // 单个旧文件删除失败不影响后续覆盖
                }
            });
        } catch (IOException ignored) {
            // 旧目录清理失败时由后续写入覆盖
        }
    }
}
