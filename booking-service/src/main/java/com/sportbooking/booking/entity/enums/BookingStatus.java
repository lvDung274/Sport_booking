package com.sportbooking.booking.entity.enums;

import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.Converter;
import java.util.Arrays;
import java.util.Optional;

public enum BookingStatus implements DbEnum {
    PENDING("cho_xac_nhan"),
    CONFIRMED("da_xac_nhan"),
    COMPLETED("hoan_thanh"),
    CANCELLED("da_huy");

    private final String value;

    BookingStatus(String value) {
        this.value = value;
    }

    @Override
    @JsonValue
    public String getValue() {
        return value;
    }

    public static Optional<BookingStatus> fromValue(String value) {
        return Arrays.stream(values()).filter(e -> e.value.equals(value)).findFirst();
    }

    @Converter(autoApply = true)
    public static class JpaConverter extends DbEnumConverter<BookingStatus> {
        public JpaConverter() {
            super(BookingStatus.class);
        }
    }
}
