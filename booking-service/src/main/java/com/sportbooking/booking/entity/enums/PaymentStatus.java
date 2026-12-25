package com.sportbooking.booking.entity.enums;

import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.Converter;
import java.util.Arrays;
import java.util.Optional;

public enum PaymentStatus implements DbEnum {
    UNPAID("chua_thanh_toan"),
    PENDING("cho_thanh_toan"),
    PAID("da_thanh_toan");

    private final String value;

    PaymentStatus(String value) {
        this.value = value;
    }

    @Override
    @JsonValue
    public String getValue() {
        return value;
    }

    public static Optional<PaymentStatus> fromValue(String value) {
        return Arrays.stream(values()).filter(e -> e.value.equals(value)).findFirst();
    }

    @Converter(autoApply = true)
    public static class JpaConverter extends DbEnumConverter<PaymentStatus> {
        public JpaConverter() {
            super(PaymentStatus.class);
        }
    }
}
