package com.sportbooking.booking.service;

import com.sportbooking.booking.client.CourtClient;
import com.sportbooking.booking.client.Directory;
import com.sportbooking.booking.exception.ApiException;
import com.sportbooking.booking.repository.BookingRepository;
import com.sportbooking.booking.util.Formats;
import com.sportbooking.booking.util.Values;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Free places per slot: court-service knows slots and prices, this service knows the bookings. */
@Service
public class AvailabilityService {

    public record SlotAvailability(Integer timeSlotId, String startTime, String endTime, String price,
            String scheduleStatus, long bookedCount, long availableCount, int capacity, String status,
            Object finalPrice) {
    }

    private final Directory directory;
    private final BookingRepository bookings;

    public AvailabilityService(Directory directory, BookingRepository bookings) {
        this.directory = directory;
        this.bookings = bookings;
    }

    public List<SlotAvailability> availability(Integer courtId, String dateText) {
        LocalDate date = Values.date(dateText);
        if (date == null) {
            throw ApiException.badRequest("Dữ liệu kiểm tra lịch không hợp lệ");
        }
        CourtClient.CourtInfo court = directory.court(courtId)
                .filter(c -> BookingService.ACTIVE_COURT.equals(c.status()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sân"));
        int capacity = court.capacity();

        return directory.slots(courtId, date).stream().map(slot -> {
            long booked = bookings.bookedQuantity(courtId, date, slot.timeSlotId(), BookingService.OCCUPYING);
            long available = Math.max(0, capacity - booked);
            String status = "Closed";
            if (BookingService.hasStarted(date, LocalTime.parse(slot.startTime()))) {
                status = "Closed";
            } else if (available <= 0) {
                status = "Full";
            } else if ("Mo".equals(slot.scheduleStatus())) {
                status = slot.price() != null ? "Available" : "NoPrice";
            }
            String price = Formats.decimal(slot.price());
            return new SlotAvailability(slot.timeSlotId(), slot.startTime(), slot.endTime(), price,
                    slot.scheduleStatus(), booked, available, capacity, status,
                    price == null ? (Object) 0 : price);
        }).toList();
    }
}
