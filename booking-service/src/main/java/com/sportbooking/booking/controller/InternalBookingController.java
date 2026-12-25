package com.sportbooking.booking.controller;

import com.sportbooking.booking.repository.BookingRepository;
import com.sportbooking.booking.repository.ReviewRepository;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** For other services only. */
@RestController
public class InternalBookingController {

    public record ReviewStats(Integer courtId, long total, Double average) {
    }

    private final BookingRepository bookings;
    private final ReviewRepository reviews;

    public InternalBookingController(BookingRepository bookings, ReviewRepository reviews) {
        this.bookings = bookings;
        this.reviews = reviews;
    }

    @GetMapping("/internal/reviews/stats")
    public List<ReviewStats> reviewStats(@RequestParam List<Integer> courtIds) {
        return reviews.statsOf(courtIds).stream()
                .map(s -> new ReviewStats(s.getCourtId(), s.getTotal(), s.getAverage()))
                .toList();
    }

    @GetMapping("/internal/time-slots/{timeSlotId}/booked")
    public boolean isSlotBooked(@PathVariable Integer timeSlotId) {
        return bookings.existsByTimeSlotId(timeSlotId);
    }

    /** A court was deleted: its bookings go with it, payments and reviews by ON DELETE CASCADE. */
    @DeleteMapping("/internal/courts/{courtId}")
    public void deleteCourtData(@PathVariable Integer courtId) {
        bookings.deleteAllInBatch(bookings.findByCourtId(courtId));
    }
}
