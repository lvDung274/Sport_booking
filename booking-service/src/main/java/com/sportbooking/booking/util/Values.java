package com.sportbooking.booking.util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** Lenient parsing of request values that may arrive as numbers or strings. */
public final class Values {

    private Values() {
    }

    public static String text(Object value) {
        return value == null ? "" : value.toString().trim();
    }

    public static BigDecimal decimal(Object value) {
        try {
            return new BigDecimal(text(value));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** Returns null unless the value is a whole number that fits in an int. */
    public static Integer integer(Object value) {
        BigDecimal number = decimal(value);
        if (number == null) {
            return null;
        }
        try {
            return number.intValueExact();
        } catch (ArithmeticException ex) {
            return null;
        }
    }

    public static LocalDate date(Object value) {
        try {
            return LocalDate.parse(text(value));
        } catch (DateTimeParseException ex) {
            return null;
        }
    }
}
