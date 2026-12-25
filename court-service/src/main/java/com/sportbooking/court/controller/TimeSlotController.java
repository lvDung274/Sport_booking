package com.sportbooking.court.controller;

import com.sportbooking.court.dto.MessageResponse;
import com.sportbooking.court.dto.TimeSlotResponse;
import com.sportbooking.court.security.CurrentUser;
import com.sportbooking.court.service.TimeSlotService;
import com.sportbooking.court.util.Values;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class TimeSlotController {

    private final TimeSlotService service;

    public TimeSlotController(TimeSlotService service) {
        this.service = service;
    }

    @GetMapping("/time-slots")
    public List<TimeSlotResponse> templates(@RequestParam(required = false) Integer courtId) {
        return service.list(courtId);
    }

    @GetMapping("/courts/{courtId}/time-slots")
    public List<TimeSlotResponse> ofCourt(@PathVariable Integer courtId) {
        return service.list(courtId);
    }

    @PostMapping("/courts/{courtId}/time-slots")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> add(@PathVariable Integer courtId, @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal Jwt jwt) {
        Integer id = service.add(courtId, Values.text(body.get("startTime")), Values.text(body.get("endTime")),
                CurrentUser.id(jwt));
        return Map.of("message", "Thêm khung giờ thành công", "timeSlotId", id);
    }

    @PostMapping("/courts/{courtId}/time-slots/copy-default")
    public Map<String, Object> copyDefaults(@PathVariable Integer courtId, @AuthenticationPrincipal Jwt jwt) {
        int count = service.copyDefaults(courtId, CurrentUser.id(jwt));
        return Map.of("message", count > 0 ? "Đã sao chép " + count + " khung giờ mẫu" : "Sân đã có khung giờ riêng",
                "count", count);
    }

    @DeleteMapping("/courts/{courtId}/time-slots/{timeSlotId}")
    public MessageResponse delete(@PathVariable Integer courtId, @PathVariable Integer timeSlotId,
            @AuthenticationPrincipal Jwt jwt) {
        service.delete(courtId, timeSlotId, CurrentUser.id(jwt));
        return new MessageResponse("Xóa khung giờ thành công");
    }
}
