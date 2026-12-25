package com.sportbooking.booking.entity.enums;

import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.Converter;
import java.util.Arrays;
import java.util.Optional;

public enum ScheduleStatus implements DbEnum {
    OPEN("Mo"),
    CLOSED("Dong"),
    MAINTENANCE("BaoTri");

    private final String value;

    ScheduleStatus(String value) {
        this.value = value;
    }

    @Override
    @JsonValue
    public String getValue() {
        return value;
    }

    public static Optional<ScheduleStatus> fromValue(String value) {
        return Arrays.stream(values()).filter(e -> e.value.equals(value)).findFirst();
    }

    @Converter(autoApply = true)
    public static class JpaConverter extends DbEnumConverter<ScheduleStatus> {
        public JpaConverter() {
            super(ScheduleStatus.class);
        }
    }
}
