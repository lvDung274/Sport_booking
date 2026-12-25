package com.sportbooking.court.client;

import com.sportbooking.court.exception.ApiException;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Calls to booking-service, protected by a circuit breaker. */
@Component
public class BookingGateway {

    private static final Logger log = LoggerFactory.getLogger(BookingGateway.class);

    private final BookingClient client;
    private final CircuitBreakerFactory<?, ?> breakers;

    public BookingGateway(BookingClient client, CircuitBreakerFactory<?, ?> breakers) {
        this.client = client;
        this.breakers = breakers;
    }

    /** Ratings are extra information: without booking-service the courts are still listed. */
    public Map<Integer, BookingClient.ReviewStats> reviewStats(List<Integer> courtIds) {
        if (courtIds.isEmpty()) {
            return Map.of();
        }
        return call(() -> client.reviewStats(courtIds), ex -> {
            log.warn("booking-service unavailable, ratings omitted: {}", ex.toString());
            return List.<BookingClient.ReviewStats>of();
        }).stream().collect(Collectors.toMap(BookingClient.ReviewStats::courtId, s -> s));
    }

    public boolean isSlotBooked(Integer timeSlotId) {
        return call(() -> client.isSlotBooked(timeSlotId), this::unavailable);
    }

    public void deleteCourtData(Integer courtId) {
        call(() -> {
            client.deleteCourtData(courtId);
            return true;
        }, this::unavailable);
    }

    private <T> T call(Supplier<T> request, Function<Throwable, T> fallback) {
        return breakers.create("booking-service").run(request, fallback);
    }

    private <T> T unavailable(Throwable ex) {
        log.error("booking-service call failed", ex);
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Dịch vụ đặt sân tạm thời không khả dụng");
    }
}
