package com.sportbooking.booking.controller;

import com.sportbooking.booking.dto.MessageResponse;
import com.sportbooking.booking.security.CurrentUser;
import com.sportbooking.booking.service.ReviewService;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/courts/{courtId}/reviews")
public class ReviewController {

    private final ReviewService service;

    public ReviewController(ReviewService service) {
        this.service = service;
    }

    @GetMapping
    public ReviewService.CourtReviews ofCourt(@PathVariable Integer courtId) {
        return service.ofCourt(courtId);
    }

    @GetMapping("/eligibility")
    public ReviewService.Eligibility eligibility(@PathVariable Integer courtId, @AuthenticationPrincipal Jwt jwt) {
        return service.eligibility(courtId, CurrentUser.id(jwt));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse create(@PathVariable Integer courtId, @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal Jwt jwt) {
        service.create(courtId, body, CurrentUser.id(jwt));
        return new MessageResponse("Cảm ơn bạn đã đánh giá sân");
    }
}
