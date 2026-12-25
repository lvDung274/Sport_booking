package com.sportbooking.auth.entity.enums;

import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.Converter;
import java.util.Arrays;
import java.util.Optional;

public enum Gender implements DbEnum {
    MALE("Nam"),
    FEMALE("Nu"),
    OTHER("Khac");

    private final String value;

    Gender(String value) {
        this.value = value;
    }

    @Override
    @JsonValue
    public String getValue() {
        return value;
    }

    public static Optional<Gender> fromValue(String value) {
        return Arrays.stream(values()).filter(e -> e.value.equals(value)).findFirst();
    }

    @Converter(autoApply = true)
    public static class JpaConverter extends DbEnumConverter<Gender> {
        public JpaConverter() {
            super(Gender.class);
        }
    }
}
