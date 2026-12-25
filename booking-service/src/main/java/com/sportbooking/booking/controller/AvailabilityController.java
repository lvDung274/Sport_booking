package com.sportbooking.booking.controller;

import com.sportbooking.booking.service.AvailabilityService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AvailabilityController {

    private final AvailabilityService service;

    public AvailabilityController(AvailabilityService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/courts/{courtId}/availability")
    public List<AvailabilityService.SlotAvailability> availability(@PathVariable Integer courtId,
            @RequestParam(required = false) String date) {
        return service.availability(courtId, date);
    }
}
