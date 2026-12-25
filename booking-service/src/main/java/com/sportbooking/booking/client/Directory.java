package com.sportbooking.booking.client;

import com.sportbooking.booking.exception.ApiException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Data owned by other services, read through circuit breakers. Lookups used only for display degrade to
 * empty names; lookups that decide what a user may do fail with 503.
 */
@Component
public class Directory {

    private static final Logger log = LoggerFactory.getLogger(Directory.class);

    private final AuthClient auth;
    private final CourtClient courts;
    private final CircuitBreakerFactory<?, ?> breakers;

    public Directory(AuthClient auth, CourtClient courts, CircuitBreakerFactory<?, ?> breakers) {
        this.auth = auth;
        this.courts = courts;
        this.breakers = breakers;
    }

    public Map<Integer, AuthClient.UserInfo> users(Collection<Integer> ids) {
        List<Integer> wanted = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (wanted.isEmpty()) {
            return Map.of();
        }
        return call("auth-service", () -> auth.users(wanted), ex -> degraded("auth-service", ex,
                List.<AuthClient.UserInfo>of())).stream()
                .collect(Collectors.toMap(AuthClient.UserInfo::id, u -> u));
    }

    public Map<Integer, CourtClient.CourtInfo> courtsForDisplay(Collection<Integer> ids) {
        List<Integer> wanted = ids.stream().distinct().toList();
        if (wanted.isEmpty()) {
            return Map.of();
        }
        return call("court-service", () -> courts.courts(wanted), ex -> degraded("court-service", ex,
                List.<CourtClient.CourtInfo>of())).stream()
                .collect(Collectors.toMap(CourtClient.CourtInfo::id, c -> c));
    }

    public Optional<CourtClient.CourtInfo> court(Integer id) {
        return call("court-service", () -> courts.courts(List.of(id)), this::<List<CourtClient.CourtInfo>>unavailable)
                .stream().findFirst();
    }

    public List<CourtClient.SlotInfo> slots(Integer courtId, LocalDate date) {
        return call("court-service", () -> courts.slots(courtId, date.toString()), this::unavailable);
    }

    public List<Integer> courtIdsOf(Integer ownerId) {
        return call("court-service", () -> courts.courtIds(ownerId), this::unavailable);
    }

    private <T> T call(String service, Supplier<T> request, Function<Throwable, T> fallback) {
        return breakers.create(service).run(request, fallback);
    }

    private <T> T degraded(String service, Throwable ex, T value) {
        log.warn("{} unavailable, showing incomplete data: {}", service, ex.toString());
        return value;
    }

    private <T> T unavailable(Throwable ex) {
        log.error("court-service call failed", ex);
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Dịch vụ sân tạm thời không khả dụng");
    }
}
