package com.deek.blog.theme;

import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAccessor;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Halo 主题里既会出现 {@code #dates.format(...)}，也会出现 {@code #temporals.format(...)}。
 * Thymeleaf 自带的 #dates 只接受 java.util.Date，而本站文章时间是 LocalDateTime；
 * 这里统一接受 Date、Calendar、数字时间戳以及 java.time 类型，避免主题因时间类型不同而整页 500。
 */
public final class ThemeDates {

    private final Locale locale;
    private final ZoneId zone;

    public ThemeDates(Locale locale) {
        this.locale = locale == null ? Locale.SIMPLIFIED_CHINESE : locale;
        this.zone = ZoneId.systemDefault();
    }

    public String format(Object target) {
        return format(target, "yyyy-MM-dd");
    }

    public String format(Object target, String pattern) {
        if (target == null) return "";
        String actualPattern = pattern == null || pattern.isBlank() ? "yyyy-MM-dd" : pattern;
        if (target instanceof Date || target instanceof Calendar || target instanceof Number) {
            SimpleDateFormat format = new SimpleDateFormat(actualPattern, locale);
            return format.format(toDate(target));
        }
        TemporalAccessor temporal = toTemporal(target);
        if (temporal == null) return String.valueOf(target);
        return DateTimeFormatter.ofPattern(actualPattern, locale).withZone(zone).format(temporal);
    }

    public String formatISO(Object target) {
        if (target == null) return "";
        ZonedDateTime value = toZoned(target);
        if (value == null) return String.valueOf(target);
        return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(value);
    }

    public Integer year(Object target) { return field(target, "year"); }
    public Integer month(Object target) { return field(target, "month"); }
    public Integer day(Object target) { return field(target, "day"); }
    public Integer hour(Object target) { return field(target, "hour"); }
    public Integer minute(Object target) { return field(target, "minute"); }
    public Integer second(Object target) { return field(target, "second"); }
    public Integer millisecond(Object target) { return field(target, "millisecond"); }
    public Integer dayOfWeek(Object target) { return field(target, "dayOfWeek"); }

    public String monthName(Object target) {
        return formatTemporal(target, DateTimeFormatter.ofPattern("MMMM", locale));
    }

    public String monthNameShort(Object target) {
        return formatTemporal(target, DateTimeFormatter.ofPattern("MMM", locale));
    }

    public String dayOfWeekName(Object target) {
        return formatTemporal(target, DateTimeFormatter.ofPattern("EEEE", locale));
    }

    public String dayOfWeekNameShort(Object target) {
        return formatTemporal(target, DateTimeFormatter.ofPattern("EEE", locale));
    }

    public Date createNow() {
        return new Date();
    }

    public Date createToday() {
        return Date.from(LocalDate.now(zone).atStartOfDay(zone).toInstant());
    }

    private String formatTemporal(Object target, DateTimeFormatter formatter) {
        if (target == null) return "";
        TemporalAccessor temporal = toTemporal(target);
        if (temporal == null) return String.valueOf(target);
        return formatter.withZone(zone).format(temporal);
    }

    private Integer field(Object target, String field) {
        if (target == null) return null;
        if (field.equals("millisecond") && (target instanceof Date || target instanceof Calendar || target instanceof Number)) {
            Calendar calendar = Calendar.getInstance();
            calendar.setTime(toDate(target));
            return calendar.get(Calendar.MILLISECOND);
        }
        TemporalAccessor temporal = toTemporal(target);
        if (temporal == null) return null;
        ZonedDateTime value = toZoned(target);
        if (value == null) return null;
        return switch (field) {
            case "year" -> value.getYear();
            case "month" -> value.getMonthValue();
            case "day" -> value.getDayOfMonth();
            case "hour" -> value.getHour();
            case "minute" -> value.getMinute();
            case "second" -> value.getSecond();
            case "millisecond" -> value.getNano() / 1_000_000;
            case "dayOfWeek" -> value.getDayOfWeek().getValue();
            default -> null;
        };
    }

    private TemporalAccessor toTemporal(Object value) {
        if (value instanceof TemporalAccessor temporal) return temporal;
        if (value instanceof Date || value instanceof Calendar || value instanceof Number) {
            return toDate(value).toInstant();
        }
        if (value instanceof CharSequence text) {
            String raw = text.toString().trim();
            if (raw.isEmpty()) return null;
            try {
                return Instant.parse(raw);
            } catch (Exception ignored) {
            }
            try {
                return LocalDateTime.parse(raw);
            } catch (Exception ignored) {
            }
            try {
                return LocalDate.parse(raw);
            } catch (Exception ignored) {
            }
            return null;
        }
        return null;
    }

    private ZonedDateTime toZoned(Object value) {
        TemporalAccessor temporal = toTemporal(value);
        if (temporal instanceof ZonedDateTime zoned) return zoned;
        if (temporal instanceof OffsetDateTime offset) return offset.atZoneSameInstant(zone);
        if (temporal instanceof Instant instant) return instant.atZone(zone);
        if (temporal instanceof LocalDateTime local) return local.atZone(zone);
        if (temporal instanceof LocalDate localDate) return localDate.atStartOfDay(zone);
        if (temporal != null) {
            try {
                return Instant.from(temporal).atZone(zone);
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private Date toDate(Object value) {
        if (value instanceof Date date) return date;
        if (value instanceof Calendar calendar) return calendar.getTime();
        if (value instanceof Number number) return new Date(number.longValue());
        TemporalAccessor temporal = toTemporal(value);
        if (temporal instanceof Instant instant) return Date.from(instant);
        if (temporal instanceof ZonedDateTime zoned) return Date.from(zoned.toInstant());
        if (temporal instanceof OffsetDateTime offset) return Date.from(offset.toInstant());
        if (temporal instanceof LocalDateTime local) return Date.from(local.atZone(zone).toInstant());
        if (temporal instanceof LocalDate localDate) return Date.from(localDate.atStartOfDay(zone).toInstant());
        return new Date();
    }
}
