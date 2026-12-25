package com.ecommerce.util;

import jakarta.servlet.http.HttpServletRequest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Date range for admin reports, from the request:
 * <ul>
 *   <li>{@code range=today|yesterday|7d|30d|month|all}: a preset;</li>
 *   <li>otherwise {@code from} / {@code to} (yyyy-MM-dd, inclusive; empty = open-ended): a custom range;</li>
 *   <li>neither parameter: the page's default preset (e.g. today for the order report).</li>
 * </ul>
 */
public final class ReportRange {

    public enum Preset {
        TODAY("today", "Today"), YESTERDAY("yesterday", "Yesterday"), LAST_7("7d", "Last 7 days"),
        LAST_30("30d", "Last 30 days"), MONTH("month", "This month"), ALL("all", "All time");

        private final String key;
        private final String label;

        Preset(String key, String label) {
            this.key = key;
            this.label = label;
        }

        public String getKey() { return key; }
        public String getLabel() { return label; }

        static Preset parse(String key) {
            for (Preset p : values()) if (p.key.equals(key)) return p;
            return null;
        }
    }

    private static final DateTimeFormatter SHOW = DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final LocalDate from;
    private final LocalDate to;
    private final Preset preset; // null for a custom range

    private ReportRange(LocalDate from, LocalDate to, Preset preset) {
        this.from = from;
        this.to = to;
        this.preset = preset;
    }

    public static ReportRange of(HttpServletRequest req, Preset defaultPreset) {
        Preset p = Preset.parse(req.getParameter("range"));
        if (p != null) return ofPreset(p);
        if (req.getParameter("from") != null || req.getParameter("to") != null) {
            LocalDate from = DateParams.parse(req.getParameter("from"));
            LocalDate to = DateParams.parse(req.getParameter("to"));
            if (from != null && to != null && to.isBefore(from)) { // swapped by mistake
                LocalDate t = from;
                from = to;
                to = t;
            }
            return new ReportRange(from, to, null);
        }
        return ofPreset(defaultPreset);
    }

    public static ReportRange ofPreset(Preset p) {
        LocalDate today = LocalDate.now();
        return switch (p) {
            case TODAY -> new ReportRange(today, today, p);
            case YESTERDAY -> new ReportRange(today.minusDays(1), today.minusDays(1), p);
            case LAST_7 -> new ReportRange(today.minusDays(6), today, p);
            case LAST_30 -> new ReportRange(today.minusDays(29), today, p);
            case MONTH -> new ReportRange(today.withDayOfMonth(1), today, p);
            case ALL -> new ReportRange(null, null, p);
        };
    }

    /** Inclusive start (start of day), or null for no lower bound. */
    public LocalDateTime getStart() { return DateParams.startOf(from); }
    /** Exclusive end (start of the next day), or null for no upper bound. */
    public LocalDateTime getEnd() { return DateParams.endOf(to); }
    public LocalDate getFrom() { return from; }
    public LocalDate getTo() { return to; }
    /** Preset key, or "custom". */
    public String getKey() { return preset == null ? "custom" : preset.getKey(); }
    public Preset[] getPresets() { return Preset.values(); }

    /** e.g. "Today (12 Dec 2026)", "Last 7 days (06 Dec 2026 – 12 Dec 2026)", "All time". */
    public String getLabel() {
        String dates = from == null && to == null ? ""
                : from != null && from.equals(to) ? from.format(SHOW)
                : (from == null ? "…" : from.format(SHOW)) + " – " + (to == null ? "…" : to.format(SHOW));
        if (preset == null) return dates.isEmpty() ? "All dates" : dates;
        return preset == Preset.ALL ? preset.getLabel() : preset.getLabel() + " (" + dates + ")";
    }
}
