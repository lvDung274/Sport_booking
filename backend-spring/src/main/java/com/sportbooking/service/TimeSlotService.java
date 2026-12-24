package com.sportbooking.service;

import com.sportbooking.dto.TimeSlotResponse;
import com.sportbooking.entity.Court;
import com.sportbooking.entity.TimeSlot;
import com.sportbooking.exception.ApiException;
import com.sportbooking.repository.TimeSlotRepository;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TimeSlotService {

    private final TimeSlotRepository slots;
    private final CourtAccess courtAccess;

    public TimeSlotService(TimeSlotRepository slots, CourtAccess courtAccess) {
        this.slots = slots;
        this.courtAccess = courtAccess;
    }

    /** The court's own slots, or the template slots when it has none. */
    @Transactional(readOnly = true)
    public List<TimeSlot> slotsOf(Integer courtId) {
        List<TimeSlot> own = courtId == null ? List.of() : slots.findByCourtIdOrderByStartTime(courtId);
        return own.isEmpty() ? slots.findByCourtIsNullOrderByStartTime() : own;
    }

    @Transactional(readOnly = true)
    public List<TimeSlotResponse> list(Integer courtId) {
        return slotsOf(courtId).stream().map(TimeSlotResponse::from).toList();
    }

    public Integer add(Integer courtId, String start, String end, Integer ownerId) {
        if (start == null || start.isBlank() || end == null || end.isBlank()) {
            throw ApiException.badRequest("Vui lòng nhập giờ bắt đầu và kết thúc");
        }
        LocalTime startTime;
        LocalTime endTime;
        try {
            startTime = LocalTime.parse(start.trim());
            endTime = LocalTime.parse(end.trim());
        } catch (DateTimeParseException ex) {
            throw ApiException.badRequest("Giờ không hợp lệ");
        }
        if (!startTime.isBefore(endTime)) {
            throw ApiException.badRequest("Giờ kết thúc phải sau giờ bắt đầu");
        }
        TimeSlot slot = new TimeSlot();
        slot.setCourt(courtAccess.requireOwned(courtId, ownerId));
        slot.setStartTime(startTime);
        slot.setEndTime(endTime);
        try {
            return slots.saveAndFlush(slot).getId();
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.badRequest("Khung giờ này đã tồn tại");
        }
    }

    public void delete(Integer courtId, Integer slotId, Integer ownerId) {
        TimeSlot slot = slots.findById(slotId)
                .filter(s -> s.getCourt() != null && s.getCourt().getId().equals(courtId))
                .orElseThrow(TimeSlotService::notOwned);
        try {
            courtAccess.requireOwned(courtId, ownerId);
        } catch (ApiException ex) {
            throw notOwned();
        }
        try {
            slots.delete(slot);
        } catch (DataIntegrityViolationException ex) {
            // still used by a price, schedule or booking
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Lỗi xóa khung giờ");
        }
    }

    /** Copies the template slots to a court that has none of its own. */
    @Transactional
    public int copyDefaults(Integer courtId, Integer ownerId) {
        Court court = courtAccess.requireOwned(courtId, ownerId);
        if (slots.existsByCourtId(courtId)) {
            return 0;
        }
        List<TimeSlot> copies = slots.findByCourtIsNullOrderByStartTime().stream().map(template -> {
            TimeSlot slot = new TimeSlot();
            slot.setCourt(court);
            slot.setStartTime(template.getStartTime());
            slot.setEndTime(template.getEndTime());
            return slot;
        }).toList();
        return slots.saveAll(copies).size();
    }

    private static ApiException notOwned() {
        return new ApiException(HttpStatus.FORBIDDEN, "Không có quyền hoặc khung giờ không tồn tại");
    }
}
