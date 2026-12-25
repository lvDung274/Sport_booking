package com.sportbooking.court.service;

import com.sportbooking.court.dto.BulkResponse;
import com.sportbooking.court.entity.Court;
import com.sportbooking.court.entity.CourtSchedule;
import com.sportbooking.court.entity.TimeSlot;
import com.sportbooking.court.entity.enums.ScheduleStatus;
import com.sportbooking.court.exception.ApiException;
import com.sportbooking.court.repository.CourtScheduleRepository;
import com.sportbooking.court.repository.TimeSlotRepository;
import com.sportbooking.court.util.Formats;
import com.sportbooking.court.util.Values;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScheduleService {

    public record ScheduleResponse(Integer scheduleId, Integer courtId, Integer timeSlotId, String date,
            ScheduleStatus status, String startTime, String endTime) {
    }

    private final CourtScheduleRepository schedules;
    private final TimeSlotRepository slots;
    private final CourtAccess courtAccess;

    public ScheduleService(CourtScheduleRepository schedules, TimeSlotRepository slots, CourtAccess courtAccess) {
        this.schedules = schedules;
        this.slots = slots;
        this.courtAccess = courtAccess;
    }

    /** Replaces the whole schedule of one day. Invalid items are reported, valid ones are saved. */
    @Transactional
    public BulkResponse replaceDay(Map<String, Object> request, Integer ownerId) {
        Integer courtId = Values.integer(request.get("courtId"));
        LocalDate date = Values.date(request.get("date"));
        if (courtId == null || date == null || !(request.get("list") instanceof List<?> items)) {
            throw ApiException.badRequest("Thiếu dữ liệu");
        }
        Court court = courtAccess.requireOwned(courtId, ownerId);
        schedules.deleteDay(courtId, date);

        List<Map<String, Object>> success = new ArrayList<>();
        List<Map<String, Object>> failed = new ArrayList<>();
        Set<Integer> used = new HashSet<>();

        for (Object raw : items) {
            Map<String, Object> item = new LinkedHashMap<>();
            if (raw instanceof Map<?, ?> map) {
                map.forEach((key, value) -> item.put(String.valueOf(key), value));
            }
            Integer slotId = Values.integer(item.get("timeSlotId"));
            String statusText = Values.text(item.get("status"));
            ScheduleStatus status = ScheduleStatus.fromValue(statusText).orElse(null);
            TimeSlot slot = slotId == null ? null : slots.findById(slotId)
                    .filter(s -> s.getCourt() == null || s.getCourt().getId().equals(courtId))
                    .orElse(null);

            String reason = null;
            if (slotId == null || statusText.isEmpty()) {
                reason = "Dữ liệu sai";
            } else if (status == null) {
                reason = "Trạng thái không hợp lệ";
            } else if (slot == null) {
                reason = "Khung giờ không tồn tại";
            } else if (!used.add(slotId)) {
                reason = "Khung giờ bị trùng";
            }
            if (reason != null) {
                item.put("reason", reason);
                failed.add(item);
                continue;
            }
            CourtSchedule schedule = new CourtSchedule();
            schedule.setCourt(court);
            schedule.setTimeSlot(slot);
            schedule.setScheduleDate(date);
            schedule.setStatus(status);
            schedules.save(schedule);
            success.add(item);
        }
        return BulkResponse.of("Cập nhật thời gian biểu thành công", success, failed);
    }

    @Transactional(readOnly = true)
    public List<ScheduleResponse> findByCourt(Integer courtId) {
        return schedules.findByCourtIdOrderByScheduleDateAscTimeSlotStartTimeAsc(courtId).stream()
                .map(s -> new ScheduleResponse(s.getId(), courtId, s.getTimeSlot().getId(),
                        Formats.date(s.getScheduleDate()), s.getStatus(),
                        Formats.time(s.getTimeSlot().getStartTime()), Formats.time(s.getTimeSlot().getEndTime())))
                .toList();
    }

    @Transactional
    public void updateStatus(Integer id, String value, Integer ownerId) {
        ScheduleStatus status = ScheduleStatus.fromValue(value)
                .orElseThrow(() -> ApiException.badRequest("Sai trạng thái"));
        schedules.findByIdAndCourtOwnerId(id, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Không có quyền cập nhật lịch này"))
                .setStatus(status);
    }

    @Transactional
    public void delete(Integer id, Integer ownerId) {
        schedules.delete(schedules.findByIdAndCourtOwnerId(id, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Không có quyền xóa lịch này")));
    }
}
