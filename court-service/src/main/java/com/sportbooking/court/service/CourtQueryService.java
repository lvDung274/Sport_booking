package com.sportbooking.court.service;

import com.sportbooking.court.dto.CourtResponse;
import com.sportbooking.court.dto.CourtSummaryResponse;
import com.sportbooking.court.entity.Court;
import com.sportbooking.court.client.BookingClient;
import com.sportbooking.court.client.BookingGateway;
import com.sportbooking.court.exception.ApiException;
import com.sportbooking.court.repository.CourtRepository;
import com.sportbooking.court.util.Values;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Public browsing: search, details and availability. */
@Service
@Transactional(readOnly = true)
public class CourtQueryService {

    public static final String ACTIVE = "HoatDong";

    private final CourtRepository courts;
    private final BookingGateway bookings;

    public CourtQueryService(CourtRepository courts, BookingGateway bookings) {
        this.courts = courts;
        this.bookings = bookings;
    }

    public List<CourtSummaryResponse> search(String courtTypeId, String province, String name) {
        Integer typeId = Values.text(courtTypeId).isEmpty() ? Integer.valueOf(0) : Values.integer(courtTypeId);
        if (typeId == null) {
            return List.of();
        }
        return summaries(courts.search(ACTIVE, typeId, province == null ? "" : province, name == null ? "" : name));
    }

    public CourtSummaryResponse details(Integer id) {
        return summaries(courts.findById(id).map(List::of).orElseThrow(CourtQueryService::notFound)).get(0);
    }

    private List<CourtSummaryResponse> summaries(List<Court> list) {
        Map<Integer, BookingClient.ReviewStats> stats = bookings.reviewStats(list.stream().map(Court::getId).toList());
        return list.stream().map(court -> {
            CourtResponse base = CourtResponse.from(court).withImageUrl(normalizeImage(court.getImageUrl()));
            BookingClient.ReviewStats s = stats.get(court.getId());
            BigDecimal average = BigDecimal.valueOf(s == null || s.average() == null ? 0 : s.average())
                    .setScale(1, RoundingMode.HALF_UP);
            return new CourtSummaryResponse(base, s == null ? 0 : s.total(), average.toPlainString());
        }).toList();
    }

    /** Only "/uploads/courts/<file>" is ever returned; anything else becomes "". */
    public static String normalizeImage(String value) {
        String path = Values.text(value).replace('\\', '/');
        int index = path.indexOf(ImageStorageService.PUBLIC_PREFIX);
        String rest = index >= 0 ? path.substring(index + ImageStorageService.PUBLIC_PREFIX.length())
                : path.startsWith("uploads/courts/") ? path.substring("uploads/courts/".length()) : "";
        String file = rest.substring(rest.lastIndexOf('/') + 1);
        return file.isEmpty() ? "" : ImageStorageService.PUBLIC_PREFIX + file;
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sân");
    }
}
