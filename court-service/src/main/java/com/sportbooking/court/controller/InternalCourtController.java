package com.sportbooking.court.controller;

import com.sportbooking.court.service.InternalCourtService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** For other services only. Unknown ids give empty results, never errors. */
@RestController
public class InternalCourtController {

    private final InternalCourtService service;

    public InternalCourtController(InternalCourtService service) {
        this.service = service;
    }

    @GetMapping("/internal/courts")
    public List<InternalCourtService.CourtInfo> byIds(@RequestParam List<Integer> ids) {
        return service.courtsByIds(ids);
    }

    @GetMapping("/internal/courts/{courtId}/slots")
    public List<InternalCourtService.SlotInfo> slots(@PathVariable Integer courtId, @RequestParam String date) {
        return service.slots(courtId, LocalDate.parse(date));
    }

    @GetMapping("/internal/owners/{ownerId}/court-ids")
    public List<Integer> courtIds(@PathVariable Integer ownerId) {
        return service.courtIdsOf(ownerId);
    }
}
