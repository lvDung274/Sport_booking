package com.sportbooking.court.client;

import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "booking-service")
public interface BookingClient {

    record ReviewStats(Integer courtId, long total, Double average) {
    }

    @GetMapping("/internal/reviews/stats")
    List<ReviewStats> reviewStats(@RequestParam("courtIds") List<Integer> courtIds);

    @GetMapping("/internal/time-slots/{timeSlotId}/booked")
    boolean isSlotBooked(@PathVariable("timeSlotId") Integer timeSlotId);

    @DeleteMapping("/internal/courts/{courtId}")
    void deleteCourtData(@PathVariable("courtId") Integer courtId);
}
