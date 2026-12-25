package com.sportbooking.court.controller;

import com.sportbooking.court.dto.BulkResponse;
import com.sportbooking.court.dto.MessageResponse;
import com.sportbooking.court.security.CurrentUser;
import com.sportbooking.court.service.PriceService;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class PriceController {

    private final PriceService service;

    public PriceController(PriceService service) {
        this.service = service;
    }

    @PostMapping("/prices/bulk")
    public BulkResponse saveAll(@RequestBody Map<String, Object> body, @AuthenticationPrincipal Jwt jwt) {
        return service.saveAll(body, CurrentUser.id(jwt));
    }

    @GetMapping("/courts/{courtId}/prices")
    public List<PriceService.PriceResponse> findByCourt(@PathVariable Integer courtId) {
        return service.findByCourt(courtId);
    }

    @PutMapping("/prices/{id}")
    public MessageResponse update(@PathVariable Integer id, @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal Jwt jwt) {
        service.update(id, body.get("price"), CurrentUser.id(jwt));
        return new MessageResponse("Cập nhật giá thành công");
    }

    @DeleteMapping("/prices/{id}")
    public MessageResponse delete(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        service.delete(id, CurrentUser.id(jwt));
        return new MessageResponse("Xóa giá thành công");
    }

    @DeleteMapping("/courts/{courtId}/time-slots/{timeSlotId}/prices")
    public MessageResponse deleteByTimeSlot(@PathVariable Integer courtId, @PathVariable Integer timeSlotId,
            @AuthenticationPrincipal Jwt jwt) {
        service.deleteByTimeSlot(courtId, timeSlotId, CurrentUser.id(jwt));
        return new MessageResponse("Xóa giá thành công");
    }
}
