package com.sportbooking.controller;

import com.sportbooking.dto.CourtSummaryResponse;
import com.sportbooking.service.CourtQueryService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/courts")
public class CourtQueryController {

    private final CourtQueryService service;

    public CourtQueryController(CourtQueryService service) {
        this.service = service;
    }

    @GetMapping("/search")
    public List<CourtSummaryResponse> search(@RequestParam(required = false) String courtTypeId,
            @RequestParam(required = false) String province, @RequestParam(required = false) String courtName) {
        return service.search(courtTypeId, province, courtName);
    }

    @GetMapping("/{id}/details")
    public CourtSummaryResponse details(@PathVariable Integer id) {
        return service.details(id);
    }

    @GetMapping("/{courtId}/availability")
    public List<CourtQueryService.SlotAvailability> availability(@PathVariable Integer courtId,
            @RequestParam(required = false) String date) {
        return service.availability(courtId, date);
    }
}
