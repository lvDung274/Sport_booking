package com.sportbooking.court.controller;

import com.sportbooking.court.dto.BulkResponse;
import com.sportbooking.court.dto.MessageResponse;
import com.sportbooking.court.security.CurrentUser;
import com.sportbooking.court.service.ScheduleService;
import com.sportbooking.court.util.Values;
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
public class ScheduleController {

    private final ScheduleService service;

    public ScheduleController(ScheduleService service) {
        this.service = service;
    }

    @PostMapping("/schedules/bulk")
    public BulkResponse replaceDay(@RequestBody Map<String, Object> body, @AuthenticationPrincipal Jwt jwt) {
        return service.replaceDay(body, CurrentUser.id(jwt));
    }

    @GetMapping("/courts/{courtId}/schedules")
    public List<ScheduleService.ScheduleResponse> findByCourt(@PathVariable Integer courtId) {
        return service.findByCourt(courtId);
    }

    @PutMapping("/schedules/{id}")
    public MessageResponse update(@PathVariable Integer id, @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal Jwt jwt) {
        service.updateStatus(id, Values.text(body.get("status")), CurrentUser.id(jwt));
        return new MessageResponse("Cập nhật thành công");
    }

    @DeleteMapping("/schedules/{id}")
    public MessageResponse delete(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        service.delete(id, CurrentUser.id(jwt));
        return new MessageResponse("Xóa thành công");
    }
}
