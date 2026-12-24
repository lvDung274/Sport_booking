package com.sportbooking.dto;

import com.sportbooking.entity.TimeSlot;
import com.sportbooking.util.Formats;

public record TimeSlotResponse(Integer timeSlotId, Integer courtId, String startTime, String endTime) {

    public static TimeSlotResponse from(TimeSlot slot) {
        return new TimeSlotResponse(slot.getId(), slot.getCourt() == null ? null : slot.getCourt().getId(),
                Formats.time(slot.getStartTime()), Formats.time(slot.getEndTime()));
    }
}
