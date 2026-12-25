package com.sportbooking.booking.client;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "court-service")
public interface CourtClient {

    record CourtInfo(Integer id, Integer ownerId, String name, String imageUrl, String status, int capacity) {
    }

    record SlotInfo(Integer timeSlotId, String startTime, String endTime, BigDecimal price, String scheduleStatus) {
    }

    @GetMapping("/internal/courts")
    List<CourtInfo> courts(@RequestParam("ids") List<Integer> ids);

    @GetMapping("/internal/courts/{courtId}/slots")
    List<SlotInfo> slots(@PathVariable("courtId") Integer courtId, @RequestParam("date") String date);

    @GetMapping("/internal/owners/{ownerId}/court-ids")
    List<Integer> courtIds(@PathVariable("ownerId") Integer ownerId);
}
