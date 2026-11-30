package com.deek.blog.theme;

import org.springframework.context.MessageSource;
import org.springframework.context.MessageSourceResolvable;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/** Halo 主题的 i18n/default.properties + i18n/zh_CN.properties。 */
public class ThemeMessageSource implements MessageSource {

    private final Path i18nDir;
    private final Map<String, Map<String, String>> cache = new ConcurrentHashMap<>();

    public ThemeMessageSource(Path i18nDir) {
        this.i18nDir = i18nDir;
    }

    @Override
    public String getMessage(String code, Object[] args, String defaultMessage, Locale locale) {
        Map<String, String> messages = messages(locale);
        String value = messages.getOrDefault(code, defaultMessage);
        if (value == null) return code;
        if (args == null || args.length == 0) return value;
        try {
            return MessageFormat.format(value, args);
        } catch (IllegalArgumentException ignored) {
            return value;
        }
    }

    @Override
    public String getMessage(String code, Object[] args, Locale locale) {
        return getMessage(code, args, null, locale);
    }

    @Override
    public String getMessage(MessageSourceResolvable resolvable, Locale locale) {
        String[] codes = resolvable.getCodes();
        Object[] args = resolvable.getArguments();
        if (codes != null) {
            for (String code : codes) {
                String value = getMessage(code, args, null, locale);
                if (value != null) return value;
            }
        }
        return resolvable.getDefaultMessage();
    }

    private Map<String, String> messages(Locale locale) {
        String lang = locale == null ? "zh_CN" : locale.toString();
        String key = lang.isBlank() ? "default" : lang;
        return cache.computeIfAbsent(key, ignored -> load(locale));
    }

    private Map<String, String> load(Locale locale) {
        Map<String, String> merged = new LinkedHashMap<>();
        loadInto(merged, i18nDir.resolve("default.properties"));
        if (locale != null && !locale.toString().isBlank()) {
            loadInto(merged, i18nDir.resolve(locale + ".properties"));
            if (locale.getLanguage() != null && !locale.getLanguage().isBlank()) {
                loadInto(merged, i18nDir.resolve(locale.getLanguage() + ".properties"));
            }
        }
        return merged;
    }

    private void loadInto(Map<String, String> target, Path file) {
        if (file == null || !Files.isRegularFile(file)) return;
        try {
            Properties properties = new Properties();
            properties.load(new StringReader(Files.readString(file, StandardCharsets.UTF_8)));
            properties.forEach((key, value) -> target.put(String.valueOf(key), String.valueOf(value)));
        } catch (IOException ignored) {
            // 单个语言文件损坏时保留默认语言
        }
    }
}
