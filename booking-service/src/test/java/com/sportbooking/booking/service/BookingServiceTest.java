package com.sportbooking.booking.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sportbooking.booking.client.CourtClient;
import com.sportbooking.booking.client.Directory;
import com.sportbooking.booking.exception.ApiException;
import com.sportbooking.booking.repository.BookingRepository;
import com.sportbooking.booking.repository.PaymentRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class BookingServiceTest {

    private final BookingRepository bookings = mock(BookingRepository.class);
    private final Directory directory = mock(Directory.class);
    private final BookingService service = new BookingService(bookings, mock(PaymentRepository.class), directory);

    private ApiException book(LocalDate date, String start, long alreadyBooked, int quantity) {
        when(directory.court(1)).thenReturn(Optional.of(
                new CourtClient.CourtInfo(1, 9, "Sân A", "", BookingService.ACTIVE_COURT, 2)));
        when(directory.slots(1, date)).thenReturn(List.of(
                new CourtClient.SlotInfo(5, start, "23:59", new BigDecimal("100000"), "Mo")));
        when(bookings.bookedQuantity(anyInt(), any(), anyInt(), any())).thenReturn(alreadyBooked);
        return assertThrows(ApiException.class, () -> service.create(Map.of("courtId", 1, "timeSlotId", 5,
                "bookingDate", date.toString(), "quantity", quantity), 3));
    }

    private static LocalDate today() {
        return LocalDate.now(BookingService.VIETNAM);
    }

    @Test
    void fullSlotReturnsConflict() {
        assertEquals(HttpStatus.CONFLICT, book(today().plusDays(1), "18:00", 2, 1).getStatus());
        verify(bookings, never()).save(any());
    }

    @Test
    void notEnoughCourtsLeftReturnsConflict() {
        assertEquals(HttpStatus.CONFLICT, book(today().plusDays(1), "18:00", 1, 2).getStatus());
    }

    @Test
    void slotAlreadyStartedTodayIsRejected() {
        ApiException error = book(today(), "00:00", 0, 1);
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        assertEquals("Khung giờ này đã bắt đầu, vui lòng chọn khung giờ khác", error.getMessage());
        verify(bookings, never()).save(any());
    }

    @Test
    void pastDateIsRejected() {
        assertEquals(HttpStatus.BAD_REQUEST, book(today().minusDays(1), "18:00", 0, 1).getStatus());
    }
}
