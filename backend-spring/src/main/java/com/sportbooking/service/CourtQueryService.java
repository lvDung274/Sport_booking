package com.sportbooking.service;

import com.sportbooking.dto.CourtResponse;
import com.sportbooking.dto.CourtSummaryResponse;
import com.sportbooking.entity.Court;
import com.sportbooking.entity.CourtPrice;
import com.sportbooking.entity.CourtSchedule;
import com.sportbooking.entity.TimeSlot;
import com.sportbooking.entity.enums.BookingStatus;
import com.sportbooking.entity.enums.ScheduleStatus;
import com.sportbooking.exception.ApiException;
import com.sportbooking.repository.BookingRepository;
import com.sportbooking.repository.CourtPriceRepository;
import com.sportbooking.repository.CourtRepository;
import com.sportbooking.repository.CourtScheduleRepository;
import com.sportbooking.repository.ReviewRepository;
import com.sportbooking.util.Formats;
import com.sportbooking.util.Values;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Public browsing: search, details and availability. */
@Service
@Transactional(readOnly = true)
public class CourtQueryService {

    public static final String ACTIVE = "HoatDong";

    public record SlotAvailability(Integer timeSlotId, String startTime, String endTime, String price,
            ScheduleStatus scheduleStatus, long bookedCount, long availableCount, int capacity, String status,
            Object finalPrice) {
    }

    private final CourtRepository courts;
    private final ReviewRepository reviews;
    private final CourtPriceRepository prices;
    private final CourtScheduleRepository schedules;
    private final BookingRepository bookings;
    private final TimeSlotService timeSlots;

    public CourtQueryService(CourtRepository courts, ReviewRepository reviews, CourtPriceRepository prices,
            CourtScheduleRepository schedules, BookingRepository bookings, TimeSlotService timeSlots) {
        this.courts = courts;
        this.reviews = reviews;
        this.prices = prices;
        this.schedules = schedules;
        this.bookings = bookings;
        this.timeSlots = timeSlots;
    }

    /** Day numbering used by prices: 2 = Monday ... 8 = Sunday. */
    public static int dayOfWeek(LocalDate date) {
        return date.getDayOfWeek().getValue() + 1;
    }

    /** Statuses that occupy a court. */
    public static final List<BookingStatus> OCCUPYING =
            List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED, BookingStatus.COMPLETED);

    public List<CourtSummaryResponse> search(String courtTypeId, String province, String name) {
        Integer typeId = Values.text(courtTypeId).isEmpty() ? Integer.valueOf(0) : Values.integer(courtTypeId);
        if (typeId == null) {
            return List.of();
        }
        return courts.search(ACTIVE, typeId, province == null ? "" : province, name == null ? "" : name)
                .stream().map(this::summary).toList();
    }

    public CourtSummaryResponse details(Integer id) {
        return courts.findById(id).map(this::summary).orElseThrow(CourtQueryService::notFound);
    }

    public List<SlotAvailability> availability(Integer courtId, String dateText) {
        LocalDate date = Values.date(dateText);
        if (date == null) {
            throw ApiException.badRequest("Dữ liệu kiểm tra lịch không hợp lệ");
        }
        Court court = courts.findById(courtId).filter(c -> ACTIVE.equals(c.getStatus()))
                .orElseThrow(CourtQueryService::notFound);
        int capacity = Math.max(1, court.getQuantity());

        Map<Integer, BigDecimal> priceBySlot = prices.findByCourtIdAndDayOfWeek(courtId, dayOfWeek(date)).stream()
                .collect(Collectors.toMap(p -> p.getTimeSlot().getId(), CourtPrice::getPrice));
        Map<Integer, CourtSchedule> scheduleBySlot = schedules.findByCourtIdAndScheduleDate(courtId, date).stream()
                .collect(Collectors.toMap(s -> s.getTimeSlot().getId(), s -> s));

        return timeSlots.slotsOf(courtId).stream().map((TimeSlot slot) -> {
            BigDecimal price = priceBySlot.get(slot.getId());
            CourtSchedule schedule = scheduleBySlot.get(slot.getId());
            ScheduleStatus scheduleStatus = schedule == null ? null : schedule.getStatus();
            long booked = bookings.bookedQuantity(courtId, date, slot.getId(), OCCUPYING);
            long available = Math.max(0, capacity - booked);
            String status = "Closed";
            if (available <= 0) {
                status = "Full";
            } else if (scheduleStatus == ScheduleStatus.OPEN) {
                status = price != null ? "Available" : "NoPrice";
            }
            return new SlotAvailability(slot.getId(), Formats.time(slot.getStartTime()),
                    Formats.time(slot.getEndTime()), Formats.decimal(price), scheduleStatus, booked, available,
                    capacity, status, price == null ? (Object) 0 : Formats.decimal(price));
        }).toList();
    }

    private CourtSummaryResponse summary(Court court) {
        CourtResponse base = CourtResponse.from(court).withImageUrl(normalizeImage(court.getImageUrl()));
        ReviewRepository.Stats stats = reviews.statsOf(court.getId());
        BigDecimal average = BigDecimal.valueOf(stats.getAverage() == null ? 0 : stats.getAverage())
                .setScale(1, RoundingMode.HALF_UP);
        return new CourtSummaryResponse(base, stats.getTotal(), average.toPlainString());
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
