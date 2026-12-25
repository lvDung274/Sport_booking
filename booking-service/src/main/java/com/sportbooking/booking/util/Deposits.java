package com.sportbooking.booking.util;

import java.math.BigDecimal;

/** 30% online deposit, at least 1,000 VND. */
public final class Deposits {

    public static final double RATE = 0.3;

    private Deposits() {
    }

    public static BigDecimal deposit(BigDecimal total) {
        long rounded = round(total);
        return BigDecimal.valueOf(Math.max(1000, Math.round(rounded * RATE)));
    }

    public static BigDecimal remaining(BigDecimal total, BigDecimal paid) {
        return BigDecimal.valueOf(Math.max(0, round(total) - round(paid)));
    }

    private static long round(BigDecimal value) {
        return value == null ? 0 : Math.round(value.doubleValue());
    }
}
