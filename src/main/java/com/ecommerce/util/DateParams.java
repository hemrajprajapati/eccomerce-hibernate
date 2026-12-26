package com.ecommerce.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

/** Parses yyyy-MM-dd request parameters into an inclusive date range. */
public final class DateParams {

    private DateParams() {
    }

    public static LocalDate parse(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException _exception) {
            return null;
        }
    }

    /** Start of the given day, or null. */
    public static LocalDateTime startOf(LocalDate date) {
        return date == null ? null : date.atStartOfDay();
    }

    /** Start of the day after the given day (exclusive upper bound), or null. */
    public static LocalDateTime endOf(LocalDate date) {
        return date == null ? null : date.plusDays(1).atStartOfDay();
    }
}
