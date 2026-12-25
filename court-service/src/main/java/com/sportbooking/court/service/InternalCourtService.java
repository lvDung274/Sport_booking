package com.sportbooking.court.service;

import com.sportbooking.court.entity.Court;
import com.sportbooking.court.entity.CourtPrice;
import com.sportbooking.court.entity.CourtSchedule;
import com.sportbooking.court.repository.CourtPriceRepository;
import com.sportbooking.court.repository.CourtRepository;
import com.sportbooking.court.repository.CourtScheduleRepository;
import com.sportbooking.court.util.Formats;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Data that booking-service needs about courts. */
@Service
@Transactional(readOnly = true)
public class InternalCourtService {

    public record CourtInfo(Integer id, Integer ownerId, String name, String imageUrl, String status, int capacity) {
    }

    public record SlotInfo(Integer timeSlotId, String startTime, String endTime, BigDecimal price,
            String scheduleStatus) {
    }

    private final CourtRepository courts;
    private final CourtPriceRepository prices;
    private final CourtScheduleRepository schedules;
    private final TimeSlotService timeSlots;

    public InternalCourtService(CourtRepository courts, CourtPriceRepository prices,
            CourtScheduleRepository schedules, TimeSlotService timeSlots) {
        this.courts = courts;
        this.prices = prices;
        this.schedules = schedules;
        this.timeSlots = timeSlots;
    }

    public List<CourtInfo> courtsByIds(List<Integer> ids) {
        return courts.findAllById(ids).stream()
                .map(c -> new CourtInfo(c.getId(), c.getOwnerId(), c.getName(), c.getImageUrl(), c.getStatus(),
                        Math.max(1, c.getQuantity())))
                .toList();
    }

    public List<Integer> courtIdsOf(Integer ownerId) {
        return courts.findByOwnerIdOrderById(ownerId).stream().map(Court::getId).toList();
    }

    /** The court's slots with the price and schedule of one day. Day numbering: 2 = Monday ... 8 = Sunday. */
    public List<SlotInfo> slots(Integer courtId, LocalDate date) {
        Map<Integer, BigDecimal> priceBySlot = prices
                .findByCourtIdAndDayOfWeek(courtId, date.getDayOfWeek().getValue() + 1).stream()
                .collect(Collectors.toMap(p -> p.getTimeSlot().getId(), CourtPrice::getPrice));
        Map<Integer, CourtSchedule> scheduleBySlot = schedules.findByCourtIdAndScheduleDate(courtId, date).stream()
                .collect(Collectors.toMap(s -> s.getTimeSlot().getId(), s -> s));
        return timeSlots.slotsOf(courtId).stream().map(slot -> {
            CourtSchedule schedule = scheduleBySlot.get(slot.getId());
            return new SlotInfo(slot.getId(), Formats.time(slot.getStartTime()), Formats.time(slot.getEndTime()),
                    priceBySlot.get(slot.getId()),
                    schedule == null ? null : schedule.getStatus().getValue());
        }).toList();
    }
}
