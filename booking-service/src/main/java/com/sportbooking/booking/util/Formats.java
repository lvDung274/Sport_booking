package com.sportbooking.booking.util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/** JSON formats kept identical to the Node backend. */
public final class Formats {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter ISO_UTC = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");

    private Formats() {
    }

    /** DECIMAL columns are sent as strings, e.g. "150000.00". */
    public static String decimal(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    /** Computed amounts are sent as plain numbers, e.g. 150000. */
    public static Number number(BigDecimal value) {
        if (value == null) {
            return 0L;
        }
        BigDecimal stripped = value.stripTrailingZeros();
        return stripped.scale() <= 0 ? (Number) stripped.longValueExact() : (Number) stripped.doubleValue();
    }

    public static String time(LocalTime value) {
        return value == null ? null : value.format(TIME);
    }

    public static String date(LocalDate value) {
        return value == null ? null : value.toString();
    }

    public static String dateTime(LocalDateTime value) {
        return value == null ? null : value.format(DATE_TIME);
    }

    public static String isoUtc(LocalDateTime value) {
        return value == null ? null : value.atZone(ZoneId.systemDefault())
                .withZoneSameInstant(ZoneOffset.UTC).format(ISO_UTC);
    }
}
