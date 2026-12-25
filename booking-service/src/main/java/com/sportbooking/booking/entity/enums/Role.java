package com.sportbooking.booking.entity.enums;

import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.Converter;
import java.util.Arrays;
import java.util.Optional;

public enum Role implements DbEnum {
    CUSTOMER("KhachHang"),
    OWNER("ChuSan"),
    ADMIN("Admin");

    private final String value;

    Role(String value) {
        this.value = value;
    }

    @Override
    @JsonValue
    public String getValue() {
        return value;
    }

    public static Optional<Role> fromValue(String value) {
        return Arrays.stream(values()).filter(e -> e.value.equals(value)).findFirst();
    }

    @Converter(autoApply = true)
    public static class JpaConverter extends DbEnumConverter<Role> {
        public JpaConverter() {
            super(Role.class);
        }
    }
}
