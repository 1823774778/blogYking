package com.deek.blog.config;

import com.deek.blog.dto.SetupDtos.SetupStatus;
import com.deek.blog.service.OtaService;
import com.deek.blog.service.SetupService;
import com.deek.blog.service.storage.StoragePathResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * 启动完成后打印一次精简的运行摘要，替代 Spring / Tomcat / Hibernate 的默认刷屏日志。
 */
@Component
@Order(0)
public class StartupReporter implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(StartupReporter.class);
    private static final String RULE = "─".repeat(62);

    private final SetupService setupService;
    private final StoragePathResolver storagePathResolver;
    private final OtaService otaService;

    @Value("${app.version:}")
    private String fallbackVersion;

    public StartupReporter(SetupService setupService,
                           StoragePathResolver storagePathResolver,
                           OtaService otaService) {
        this.setupService = setupService;
        this.storagePathResolver = storagePathResolver;
        this.otaService = otaService;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            SetupStatus status = setupService.status();
            OtaService.StatusView ota = otaService.status();
            String version = version(ota);
            String redis = status.redisEnabled() ? "ON · 跨实例去重" : "OFF · 进程内去重";
            String admin = status.required() ? "WAITING" : "READY";

            StringBuilder out = new StringBuilder();
            out.append(System.lineSeparator()).append(RULE).append(System.lineSeparator());
            out.append("  墨记 · INK JOURNAL").append(System.lineSeparator());
            out.append(RULE).append(System.lineSeparator());
            row(out, "VERSION", withV(version));
            row(out, "SITE", blankAs(status.siteUrl(), "unknown"));
            row(out, "DATABASE", blankAs(status.database(), "unknown"));
            row(out, "REDIS", redis);
            row(out, "STORAGE", compactPath(storagePathResolver.root().toString()));
            row(out, "OTA", otaText(ota));
            row(out, "ADMIN", admin);
            if (status.required()) {
                row(out, "SETUP", blankAs(status.siteUrl(), "http://localhost:8080") + "/setup");
                row(out, "CONFIG", compactPath(status.configFile()));
            }
            out.append(RULE).append(System.lineSeparator());
            if (status.required()) {
                out.append("  打开上方 SETUP 地址完成初始化 · 保存后重启生效");
            } else {
                out.append("  服务已就绪 · Ctrl+C 停止");
            }
            out.append(System.lineSeparator());
            System.out.print(out);
        } catch (Exception e) {
            log.warn("启动摘要打印失败：{}", e.getMessage());
        }
    }

    private String version(OtaService.StatusView ota) {
        String value = ota.version();
        if (value == null || value.isBlank() || "未知".equals(value)) {
            value = fallbackVersion == null ? "" : fallbackVersion.trim();
        }
        return value.isBlank() ? "unknown" : value;
    }

    private static String withV(String version) {
        if ("unknown".equals(version)) return version;
        return version.startsWith("v") ? version : "v" + version;
    }

    private static String otaText(OtaService.StatusView ota) {
        if (!ota.enabled()) return "OFF";
        String mode = blankAs(ota.mode(), "unknown").toUpperCase(Locale.ROOT);
        return ota.canAutoUpdate() ? mode + " · AUTO" : mode + " · READ ONLY";
    }

    private static void row(StringBuilder out, String label, String value) {
        out.append("  ").append(label);
        for (int i = label.length(); i < 10; i++) {
            out.append(' ');
        }
        out.append(value).append(System.lineSeparator());
    }

    private static String blankAs(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    /** 把用户主目录缩成 ~，过长路径保留末尾两级目录，避免启动摘要折行。 */
    private static String compactPath(String value) {
        String path = blankAs(value, "unknown").replace('\\', '/');
        String home = System.getProperty("user.home", "").replace('\\', '/');
        boolean homeRelative = !home.isBlank() && path.startsWith(home);
        if (homeRelative) {
            path = "~" + path.substring(home.length());
        }
        if (path.length() > 54) {
            int last = path.lastIndexOf('/');
            int prev = last > 0 ? path.lastIndexOf('/', last - 1) : -1;
            String tail = prev >= 0 ? path.substring(prev + 1) : path.substring(last + 1);
            String prefix = homeRelative ? "~/" : "";
            if (!tail.isBlank() && prefix.length() + 4 + tail.length() <= 54) {
                path = prefix + "…/" + tail;
            } else {
                path = "…" + path.substring(path.length() - 53);
            }
        }
        return path;
    }
}
