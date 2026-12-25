package com.sportbooking.booking.entity.enums;

import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.Converter;
import java.util.Arrays;
import java.util.Optional;

public enum PaymentMethod implements DbEnum {
    AT_COURT("tai_san"),
    VNPAY("vnpay");

    private final String value;

    PaymentMethod(String value) {
        this.value = value;
    }

    @Override
    @JsonValue
    public String getValue() {
        return value;
    }

    public static Optional<PaymentMethod> fromValue(String value) {
        return Arrays.stream(values()).filter(e -> e.value.equals(value)).findFirst();
    }

    @Converter(autoApply = true)
    public static class JpaConverter extends DbEnumConverter<PaymentMethod> {
        public JpaConverter() {
            super(PaymentMethod.class);
        }
    }
}
