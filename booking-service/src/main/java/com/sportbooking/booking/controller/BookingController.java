package com.sportbooking.booking.controller;

import com.sportbooking.booking.dto.MessageResponse;
import com.sportbooking.booking.security.CurrentUser;
import com.sportbooking.booking.service.BookingService;
import com.sportbooking.booking.util.Values;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class BookingController {

    private final BookingService service;

    public BookingController(BookingService service) {
        this.service = service;
    }

    @PostMapping("/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    public BookingService.CreatedBooking create(@RequestBody Map<String, Object> body,
            @AuthenticationPrincipal Jwt jwt) {
        return service.create(body, CurrentUser.id(jwt));
    }

    @GetMapping("/bookings/me")
    public List<BookingService.HistoryItem> history(@AuthenticationPrincipal Jwt jwt) {
        return service.history(CurrentUser.id(jwt));
    }

    @GetMapping("/bookings/{id}")
    public BookingService.BookingDetail detail(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        return service.detail(id, CurrentUser.id(jwt));
    }

    @PutMapping("/bookings/{id}/cancel")
    public MessageResponse cancel(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        service.cancel(id, CurrentUser.id(jwt));
        return new MessageResponse("Hủy đơn đặt sân thành công");
    }

    @GetMapping("/owner/bookings")
    public BookingService.OwnerBookings ownerBookings(@AuthenticationPrincipal Jwt jwt) {
        return service.ownerBookings(CurrentUser.id(jwt));
    }

    @PutMapping("/owner/bookings/{id}/status")
    public MessageResponse updateStatus(@PathVariable Integer id, @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal Jwt jwt) {
        service.updateStatus(id, Values.text(body.get("status")), CurrentUser.id(jwt));
        return new MessageResponse("Cập nhật trạng thái thành công");
    }
}
