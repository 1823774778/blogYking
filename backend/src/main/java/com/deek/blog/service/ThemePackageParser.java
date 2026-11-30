package com.deek.blog.service;

import com.deek.blog.dto.ThemeDtos.ThemeField;
import com.deek.blog.dto.ThemeDtos.ThemeGroup;
import com.deek.blog.dto.ThemeDtos.ThemeOption;
import com.deek.blog.dto.ThemeDtos.ThemeSection;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 把 Halo theme.yaml / settings.yaml 转成本站可渲染的元数据和表单结构。
 * 这里只处理常见标量字段；数组、附件等复合字段保留在原始清单里，但不进入简化表单。
 */
@Component
public class ThemePackageParser {

    private static final Set<String> SELECT_TYPES = Set.of(
            "menuSelect", "singlePageSelect", "userSelect", "categorySelect", "tagSelect");

    private final ObjectMapper objectMapper;

    public ThemePackageParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public record ParsedManifest(String id, String name, String version, String author, String authorUrl,
                                 String description, String homepage, String repository, String issues,
                                 String license, String requiresVersion, Map<String, Object> raw) {
    }

    public record ParsedSettings(List<ThemeGroup> groups, Map<String, Object> defaults) {
    }

    public ParsedManifest parseManifest(String text, String fallbackId, String packageName) {
        Map<String, Object> root = loadYaml(text);
        if (root == null || root.isEmpty()) {
            throw new IllegalArgumentException("主题清单为空");
        }
        Map<String, Object> metadata = map(root.get("metadata"));
        Map<String, Object> spec = map(root.get("spec"));
        String id = firstText(metadata.get("name"), spec.get("name"), fallbackId);
        if (id == null || !id.matches("[a-z0-9][a-z0-9-]{2,63}")) {
            throw new IllegalArgumentException("主题 ID 不合法，需为 3-64 位小写字母、数字或短横线");
        }
        String name = firstText(spec.get("displayName"), spec.get("title"), id);
        String version = firstText(spec.get("version"), "1.0.0");
        Map<String, Object> authorMap = map(spec.get("author"));
        String author = firstText(authorMap.get("name"), spec.get("author"), "未知作者");
        String authorUrl = firstText(authorMap.get("website"), authorMap.get("url"));
        String description = firstText(spec.get("description"), "未提供主题描述。");
        String homepage = firstText(spec.get("homepage"));
        String repository = firstText(spec.get("repo"), spec.get("repository"));
        String issues = firstText(spec.get("issues"));
        String license = readLicense(spec.get("license"));
        String requires = firstText(spec.get("requires"), spec.get("haloVersion"));
        Map<String, Object> raw = objectMapper.convertValue(root, new TypeReference<>() {
        });
        return new ParsedManifest(id, name, version, author, authorUrl, description,
                homepage, repository, issues, license, requires, raw);
    }

    public ParsedSettings parseSettings(String text) {
        Map<String, Object> root = loadYaml(text);
        Map<String, Object> spec = map(root == null ? null : root.get("spec"));
        Object formsRaw = spec.get("forms");
        if (!(formsRaw instanceof List<?> forms)) {
            return new ParsedSettings(List.of(), new LinkedHashMap<>());
        }
        List<ThemeGroup> groups = new ArrayList<>();
        Map<String, Object> defaults = new LinkedHashMap<>();
        Map<String, String> seenNames = new LinkedHashMap<>();
        for (Object formRaw : forms) {
            Map<String, Object> form = map(formRaw);
            String key = firstText(form.get("group"), "general");
            String label = firstText(form.get("label"), "主题设置");
            MutableSection current = new MutableSection("", "");
            List<MutableSection> sections = new ArrayList<>();
            walkForm(form.get("formSchema"), current, sections, defaults, key, seenNames, List.of(key),
                    Map.of());
            List<ThemeSection> result = new ArrayList<>();
            // 默认 section 里的字段不能被后面的 group/section 挤掉。
            if (!current.fields.isEmpty() && !sections.contains(current)) {
                result.add(new ThemeSection(current.title, current.description,
                        List.copyOf(current.fields)));
            }
            for (MutableSection section : sections) {
                if (!section.fields.isEmpty()) {
                    result.add(new ThemeSection(section.title, section.description,
                            List.copyOf(section.fields)));
                }
            }
            if (result.isEmpty() && !current.fields.isEmpty()) {
                result.add(new ThemeSection("", "", List.copyOf(current.fields)));
            }
            groups.add(new ThemeGroup(key, label, result));
        }
        return new ParsedSettings(groups, defaults);
    }

    public String toYamlText(Object value) {
        // 统一转换入口，方便以后把 JSON 主题清单也写回 YAML。
        return new Yaml().dump(value);
    }

    private void walkForm(Object node, MutableSection current, List<MutableSection> sections,
                          Map<String, Object> defaults, String groupKey,
                          Map<String, String> seenNames, List<String> pathPrefix,
                          Map<String, Object> inherited) {
        if (node instanceof List<?> list) {
            for (Object child : list) {
                walkForm(child, current, sections, defaults, groupKey, seenNames, pathPrefix, inherited);
            }
            return;
        }
        if (!(node instanceof Map<?, ?> rawMap)) return;
        Map<String, Object> item = map(rawMap);

        Object formkitRaw = item.get("$formkit");
        if (formkitRaw instanceof String formkit) {
            // Halo 的 group 不是普通字段，而是一层嵌套配置；递归读取 children，
            // 这样 theme.config.sidebar.author 才会是对象，而不是一个字符串。
            if ("group".equals(formkit)) {
                String name = firstText(item.get("name"));
                String label = firstText(item.get("label"), name);
                List<String> nextPath = appendPath(pathPrefix, name);
                MutableSection groupSection = new MutableSection(label == null ? "" : label,
                        firstText(item.get("help"), ""));
                sections.add(groupSection);
                Object children = item.get("children");
                if (children != null) {
                    walkForm(children, groupSection, sections, defaults, groupKey, seenNames, nextPath,
                            map(item.get("value")));
                }
                // FormKit 的 group value 里可能出现没有对应子字段的键（例如主题作者临时注释掉了
                // postWidgets 的输入框，但模板仍在读取它）。这些键也要进入 settings，
                // 否则 theme.config.sidebar.widgets.postWidgets 会是 null。
                Map<String, Object> groupValues = map(item.get("value"));
                for (Map.Entry<String, Object> entry : groupValues.entrySet()) {
                    String key = entry.getKey();
                    boolean exists = false;
                    for (ThemeField field : groupSection.fields) {
                        List<String> fieldPath = field.path();
                        if (fieldPath != null && !fieldPath.isEmpty()
                                && key.equals(fieldPath.get(fieldPath.size() - 1))) {
                            exists = true;
                            break;
                        }
                    }
                    if (!exists) {
                        ThemeField hidden = new ThemeField(key, key, "hidden",
                                normalizeComplexDefault("json", entry.getValue()),
                                List.of(), "", null, false, null, null, null, null,
                                appendPath(nextPath, key));
                        groupSection.fields.add(hidden);
                        defaults.put(key, hidden.defaultValue());
                    }
                }
                return;
            }

            ThemeField field = toField(formkit, item, appendPath(pathPrefix,
                    firstText(item.get("name"))));
            if (field != null) {
                // FormKit 的 group 可以把整组默认值写在父级 value 里；
                // 子字段没写 value 时继承父级对应键，否则 theme.config.sidebar.widgets.postWidgets 会是 null。
                if (!item.containsKey("value") && inherited != null) {
                    Object inheritedValue = inherited.get(field.name());
                    if (inheritedValue != null) {
                        field = new ThemeField(field.name(), field.label(), field.type(),
                                normalizeComplexDefault(field.type(), inheritedValue),
                                field.options(), field.help(), field.placeholder(), field.required(),
                                field.condition(), field.min(), field.max(), field.step(), field.path());
                    }
                }
                field = ensureUniqueName(field, groupKey, seenNames);
                if (current.fields.isEmpty() && current.title.isBlank() && sections.isEmpty()) {
                    current.title = "";
                }
                current.fields.add(field);
                defaults.put(field.name(), field.defaultValue());
            }
            // array 的 children 是数组项模板，不是新的配置层级；保留为 JSON 字段即可。
            return;
        }

        String element = firstText(item.get("$el"));
        if ("div".equals(element) && isSection(item)) {
            String title = extractTitle(item);
            String description = extractDescription(item);
            MutableSection section = new MutableSection(title, description);
            sections.add(section);
            current = section;
        }

        Object children = item.get("children");
        if (children != null) {
            walkForm(children, current, sections, defaults, groupKey, seenNames, pathPrefix, inherited);
        }
    }

    private List<String> appendPath(List<String> pathPrefix, String name) {
        if (name == null || name.isBlank()) return pathPrefix == null ? List.of() : pathPrefix;
        List<String> next = new ArrayList<>(pathPrefix == null ? List.of() : pathPrefix);
        next.add(name);
        return next;
    }

    private ThemeField ensureUniqueName(ThemeField field, String groupKey,
                                        Map<String, String> seenNames) {
        String name = field.name();
        if (!seenNames.containsKey(name)) {
            seenNames.put(name, groupKey);
            return field;
        }
        String prefix = field.path() == null || field.path().isEmpty()
                ? (groupKey == null || groupKey.isBlank() ? "group" : groupKey)
                : String.join("_", field.path());
        String candidate = prefix;
        int index = 2;
        while (seenNames.containsKey(candidate)) {
            candidate = prefix + "_" + index;
            index++;
        }
        seenNames.put(candidate, groupKey);
        return new ThemeField(candidate, field.label(), field.type(), field.defaultValue(),
                field.options(), field.help(), field.placeholder(), field.required(),
                field.condition(), field.min(), field.max(), field.step(),
                field.path() == null ? List.of() : field.path());
    }

    private boolean isSection(Map<String, Object> item) {
        Map<String, Object> attrs = map(item.get("attrs"));
        String className = firstText(attrs.get("class"));
        return className != null && className.contains("mochi-settings-section");
    }

    private String extractTitle(Map<String, Object> section) {
        Object children = section.get("children");
        if (!(children instanceof List<?> list)) return "";
        for (Object child : list) {
            if (child instanceof Map<?, ?> rawChild) {
                Map<String, Object> childMap = map(rawChild);
                Map<String, Object> attrs = map(childMap.get("attrs"));
                String className = firstText(attrs.get("class"));
                if (className != null && className.contains("mochi-settings-title")) {
                    String text = extractText(childMap.get("children"));
                    if (!text.isBlank()) return text;
                }
            }
        }
        return "";
    }

    private String extractDescription(Map<String, Object> section) {
        Object children = section.get("children");
        if (!(children instanceof List<?> list)) return "";
        for (Object child : list) {
            if (child instanceof Map<?, ?> rawChild) {
                Map<String, Object> childMap = map(rawChild);
                Map<String, Object> attrs = map(childMap.get("attrs"));
                String className = firstText(attrs.get("class"));
                if (className != null && className.contains("mochi-settings-description")) {
                    return extractText(childMap.get("children"));
                }
            }
        }
        return "";
    }

    private String extractText(Object node) {
        if (node instanceof String text) return text;
        if (node instanceof List<?> list) {
            StringBuilder builder = new StringBuilder();
            for (Object child : list) {
                String text = extractText(child);
                if (!text.isBlank()) {
                    if (builder.length() > 0) builder.append(' ');
                    builder.append(text);
                }
            }
            return builder.toString().trim();
        }
        if (node instanceof Map<?, ?> rawMap) {
            Map<String, Object> map = map(rawMap);
            Map<String, Object> attrs = map(map.get("attrs"));
            String className = firstText(attrs.get("class"), "");
            if (className.contains("mochi-settings-marker")) return "";
            return extractText(map.get("children"));
        }
        return "";
    }

    private ThemeField toField(String formkit, Map<String, Object> item, List<String> path) {
        String name = firstText(item.get("name"));
        String label = firstText(item.get("label"));
        if (name == null || label == null) return null;
        String type = switch (formkit) {
            case "array", "list" -> "json";
            case "attachment" -> "attachment";
            case "iconify" -> "iconify";
            default -> formkit;
        };
        List<ThemeOption> options = readOptions(item.get("options"));
        Object defaultValue = item.containsKey("value")
                ? ("json".equals(type)
                    ? normalizeArrayDefault(item.get("value"), item.get("children"))
                    : normalizeComplexDefault(type, item.get("value")))
                : defaultFor(type, options);
        String help = firstText(item.get("help"));
        String placeholder = firstText(item.get("placeholder"));
        String validation = firstText(item.get("validation"));
        String condition = firstText(item.get("if"));
        boolean required = validation != null && validation.contains("required");
        Double min = number(item.get("min"));
        Double max = number(item.get("max"));
        Double step = number(item.get("step"));
        return new ThemeField(name, label, type, defaultValue, options, help, placeholder,
                required, condition, min, max, step,
                path == null || path.isEmpty() ? List.of(name) : path);
    }

    private List<ThemeOption> readOptions(Object optionsRaw) {
        List<ThemeOption> result = new ArrayList<>();
        collectOptions(optionsRaw, result, new LinkedHashSet<>());
        return result;
    }

    private void collectOptions(Object raw, List<ThemeOption> result, Set<String> seen) {
        if (raw instanceof List<?> list) {
            for (Object item : list) collectOptions(item, result, seen);
            return;
        }
        if (raw instanceof Map<?, ?> rawMap) {
            Map<String, Object> map = map(rawMap);
            if (map.containsKey("then") || map.containsKey("else")) {
                collectOptions(map.get("then"), result, seen);
                collectOptions(map.get("else"), result, seen);
                return;
            }
            String label = firstText(map.get("label"));
            String value = firstText(map.get("value"));
            if (value != null && !seen.contains(value)) {
                seen.add(value);
                result.add(new ThemeOption(label == null ? value : label, value));
            }
            return;
        }
        if (raw instanceof String text && !text.isBlank() && !seen.contains(text)) {
            seen.add(text);
            result.add(new ThemeOption(text, text));
        }
    }

    private Object defaultFor(String type, List<ThemeOption> options) {
        return switch (type) {
            case "switch" -> false;
            case "checkbox", "json" -> new ArrayList<>();
            case "number" -> null;
            case "radio", "select", "menuSelect", "singlePageSelect", "userSelect",
                    "categorySelect", "tagSelect" -> options.isEmpty() ? "" : options.get(0).value();
            default -> "";
        };
    }

    private Object normalizeComplexDefault(String type, Object value) {
        if ("json".equals(type)) {
            if (value == null) return new ArrayList<>();
            if (value instanceof List<?> || value instanceof Map<?, ?>) return value;
            return value;
        }
        return value == null ? "" : value;
    }

    /**
     * Halo 的 array/repeater 默认值通常只写了部分字段，但模板会直接读取 item.options.xxx。
     * 这里把 array 子字段的默认值补进每个条目，避免 widget.options 为 null。
     */
    private Object normalizeArrayDefault(Object value, Object children) {
        if (!(value instanceof List<?> list)) return normalizeComplexDefault("json", value);
        Map<String, Object> itemDefaults = formDefaults(children);
        List<Object> result = new ArrayList<>();
        for (Object entry : list) {
            if (entry instanceof Map<?, ?> rawEntry && !itemDefaults.isEmpty()) {
                Map<String, Object> merged = new LinkedHashMap<>(itemDefaults);
                merged.putAll(map(rawEntry));
                result.add(merged);
            } else {
                result.add(entry);
            }
        }
        return result;
    }

    private Map<String, Object> formDefaults(Object children) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (!(children instanceof List<?> list)) return result;
        for (Object child : list) {
            if (!(child instanceof Map<?, ?> rawChild)) continue;
            Map<String, Object> item = map(rawChild);
            String formkit = firstText(item.get("$formkit"));
            String name = firstText(item.get("name"));
            if (formkit == null || name == null) continue;
            if ("group".equals(formkit)) {
                Map<String, Object> childDefaults = map(item.get("value"));
                if (childDefaults.isEmpty()) childDefaults = formDefaults(item.get("children"));
                result.put(name, childDefaults);
            } else {
                String type = switch (formkit) {
                    case "array", "list", "repeater" -> "json";
                    default -> formkit;
                };
                Object defaultValue = item.containsKey("value")
                        ? ("json".equals(type)
                            ? normalizeArrayDefault(item.get("value"), item.get("children"))
                            : normalizeComplexDefault(type, item.get("value")))
                        : defaultFor(type, readOptions(item.get("options")));
                result.put(name, defaultValue);
            }
        }
        return result;
    }

    private Map<String, Object> loadYaml(String text) {
        Object loaded = new Yaml().load(text);
        if (loaded instanceof Map<?, ?> map) {
            return map(map);
        }
        return null;
    }

    private Map<String, Object> map(Object value) {
        if (value instanceof Map<?, ?> raw) {
            Map<String, Object> result = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : raw.entrySet()) {
                result.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            return result;
        }
        return new LinkedHashMap<>();
    }

    private String readLicense(Object raw) {
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    String name = firstText(map(map).get("name"));
                    if (name != null) return name;
                }
                if (item instanceof String text) return text;
            }
        }
        return firstText(raw);
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            if (value == null) continue;
            if (value instanceof String text && !text.isBlank()) {
                return text.isBlank() ? null : text;
            }
            if (value instanceof Number || value instanceof Boolean) {
                return String.valueOf(value);
            }
        }
        return null;
    }

    private Double number(Object raw) {
        if (raw instanceof Number number) return number.doubleValue();
        if (raw instanceof String text) {
            try {
                return Double.parseDouble(text);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static final class MutableSection {
        private String title;
        private String description;
        private final List<ThemeField> fields = new ArrayList<>();

        private MutableSection(String title, String description) {
            this.title = title;
            this.description = description;
        }
    }
}
