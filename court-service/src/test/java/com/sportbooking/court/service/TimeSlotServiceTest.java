package com.sportbooking.court.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sportbooking.court.client.BookingGateway;
import com.sportbooking.court.entity.TimeSlot;
import com.sportbooking.court.exception.ApiException;
import com.sportbooking.court.repository.TimeSlotRepository;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TimeSlotServiceTest {

    private final TimeSlotRepository slots = mock(TimeSlotRepository.class);
    private final TimeSlotService service =
            new TimeSlotService(slots, mock(CourtAccess.class), mock(BookingGateway.class));

    @BeforeEach
    void existingSlot() {
        TimeSlot slot = new TimeSlot();
        slot.setStartTime(LocalTime.of(18, 0));
        slot.setEndTime(LocalTime.of(20, 0));
        when(slots.findByCourtIdOrderByStartTime(1)).thenReturn(List.of(slot));
        when(slots.saveAndFlush(any())).thenReturn(new TimeSlot());
    }

    @ParameterizedTest
    @CsvSource({"19:00,21:00", "17:00,19:00", "18:30,19:30", "17:00,21:00", "18:00,20:00"})
    void overlappingSlotIsRejected(String start, String end) {
        ApiException error = assertThrows(ApiException.class, () -> service.add(1, start, end, 9));
        assertEquals("Khung giờ bị trùng với khung giờ đã có", error.getMessage());
        verify(slots, never()).saveAndFlush(any());
    }

    @ParameterizedTest
    @CsvSource({"16:00,18:00", "20:00,21:00"})
    void adjacentSlotIsAccepted(String start, String end) {
        service.add(1, start, end, 9);
        verify(slots).saveAndFlush(any());
    }
}
