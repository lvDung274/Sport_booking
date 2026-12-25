package com.sportbooking.booking.controller;

import com.sportbooking.booking.security.CurrentUser;
import com.sportbooking.booking.service.PaymentService;
import com.sportbooking.booking.service.VnpayService;
import com.sportbooking.booking.util.Deposits;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private static final Logger log = LoggerFactory.getLogger(PaymentController.class);

    private final PaymentService service;
    private final VnpayService vnpay;

    public PaymentController(PaymentService service, VnpayService vnpay) {
        this.service = service;
        this.vnpay = vnpay;
    }

    @GetMapping("/online/availability")
    public Map<String, Object> online() {
        boolean ready = vnpay.isConfigured();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("vnpay", Map.of("available", ready, "message", message(ready)));
        body.put("default", ready ? "vnpay" : null);
        body.put("anyAvailable", ready);
        body.put("depositRate", Deposits.RATE);
        return body;
    }

    @GetMapping("/vnpay/availability")
    public Map<String, Object> vnpayAvailability() {
        boolean ready = vnpay.isConfigured();
        return Map.of("available", ready, "message", message(ready), "depositRate", Deposits.RATE);
    }

    @GetMapping("/vnpay/ipn")
    public ResponseEntity<PaymentService.IpnResponse> ipn(@RequestParam Map<String, String> query) {
        if (!vnpay.verify(query)) {
            log.warn("VNPay IPN: invalid signature");
            return ResponseEntity.badRequest().body(new PaymentService.IpnResponse("97", "Invalid signature"));
        }
        try {
            return ResponseEntity.ok(service.processIpn(query));
        } catch (RuntimeException ex) {
            log.error("VNPay IPN failed", ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new PaymentService.IpnResponse("99", "Unknown error"));
        }
    }

    @GetMapping("/vnpay/return")
    public PaymentService.ReturnResponse vnpayReturn(@RequestParam Map<String, String> query,
            @AuthenticationPrincipal Jwt jwt) {
        return service.processReturn(query, CurrentUser.id(jwt));
    }

    @GetMapping("/{bookingId}/status")
    public PaymentService.StatusResponse status(@PathVariable Integer bookingId, @AuthenticationPrincipal Jwt jwt) {
        return service.status(bookingId, CurrentUser.id(jwt));
    }

    @PostMapping("/{bookingId}/online")
    public PaymentService.StartResponse start(@PathVariable Integer bookingId, @AuthenticationPrincipal Jwt jwt,
            HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        String ip = forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.split(",")[0].trim();
        return service.start(bookingId, CurrentUser.id(jwt), ip);
    }

    private static String message(boolean ready) {
        return ready ? "VNPay đã sẵn sàng" : VnpayService.UNAVAILABLE;
    }
}
