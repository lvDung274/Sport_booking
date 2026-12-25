package com.sportbooking.court.service;

import com.sportbooking.court.dto.BulkResponse;
import com.sportbooking.court.entity.Court;
import com.sportbooking.court.entity.CourtPrice;
import com.sportbooking.court.entity.TimeSlot;
import com.sportbooking.court.exception.ApiException;
import com.sportbooking.court.repository.CourtPriceRepository;
import com.sportbooking.court.repository.TimeSlotRepository;
import com.sportbooking.court.util.Formats;
import com.sportbooking.court.util.Values;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PriceService {

    public record PriceResponse(Integer priceId, Integer courtId, Integer timeSlotId, Integer dayOfWeek,
            String price, String startTime, String endTime) {
    }

    private static final BigDecimal WEEKEND_RATE = new BigDecimal("1.2");
    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");

    private final CourtPriceRepository prices;
    private final TimeSlotRepository slots;
    private final CourtAccess courtAccess;

    public PriceService(CourtPriceRepository prices, TimeSlotRepository slots, CourtAccess courtAccess) {
        this.prices = prices;
        this.slots = slots;
        this.courtAccess = courtAccess;
    }

    @Transactional
    public BulkResponse saveAll(Map<String, Object> request, Integer ownerId) {
        Integer courtId = Values.integer(request.get("courtId"));
        if (courtId == null || !(request.get("list") instanceof List<?> items) || items.isEmpty()) {
            throw ApiException.badRequest("Dữ liệu không hợp lệ");
        }
        Court court = courtAccess.requireOwned(courtId, ownerId);

        List<Map<String, Object>> success = new ArrayList<>();
        List<Map<String, Object>> failed = new ArrayList<>();

        for (Object raw : items) {
            Map<String, Object> item = new LinkedHashMap<>();
            if (raw instanceof Map<?, ?> map) {
                map.forEach((key, value) -> item.put(String.valueOf(key), value));
            }
            Integer slotId = Values.integer(item.get("timeSlotId"));
            Integer day = Values.integer(item.get("dayOfWeek"));
            BigDecimal price = Values.decimal(item.get("price"));

            String reason = null;
            TimeSlot slot = null;
            if (slotId == null || day == null || day == 0 || price == null || price.signum() <= 0
                    || price.compareTo(MAX_PRICE) > 0) {
                reason = "Dữ liệu sai";
            } else if (day < 2 || day > 8) {
                reason = "Thứ không hợp lệ";
            } else if ((slot = slots.findById(slotId).orElse(null)) == null) {
                reason = "Khung giờ không tồn tại";
            }
            Object sentPrice = item.get("price");
            // Weekend surcharge. Like the Node backend, only when the day is sent as a number.
            if (reason == null && item.get("dayOfWeek") instanceof Number && (day == 7 || day == 8)) {
                price = price.multiply(WEEKEND_RATE).setScale(0, RoundingMode.HALF_UP);
                sentPrice = Formats.number(price);
                if (price.compareTo(MAX_PRICE) > 0) {
                    reason = "Dữ liệu sai";
                }
            }
            if (reason != null) {
                item.put("reason", reason);
                failed.add(item);
                continue;
            }

            CourtPrice entity = prices.findByCourtIdAndTimeSlotIdAndDayOfWeek(courtId, slotId, day).orElse(null);
            String status = entity == null ? "inserted" : "updated";
            if (entity == null) {
                entity = new CourtPrice();
                entity.setCourt(court);
                entity.setTimeSlot(slot);
                entity.setDayOfWeek(day);
            }
            entity.setPrice(price.setScale(2, RoundingMode.HALF_UP));
            prices.saveAndFlush(entity);

            Map<String, Object> saved = new LinkedHashMap<>();
            saved.put("timeSlotId", item.get("timeSlotId"));
            saved.put("dayOfWeek", item.get("dayOfWeek"));
            saved.put("price", sentPrice);
            saved.put("status", status);
            success.add(saved);
        }
        return BulkResponse.of("Thêm giá hàng loạt hoàn tất", success, failed);
    }

    @Transactional(readOnly = true)
    public List<PriceResponse> findByCourt(Integer courtId) {
        return prices.findByCourtIdOrderByDayOfWeekAscTimeSlotStartTimeAsc(courtId).stream()
                .map(p -> new PriceResponse(p.getId(), courtId, p.getTimeSlot().getId(), p.getDayOfWeek(),
                        Formats.decimal(p.getPrice()), Formats.time(p.getTimeSlot().getStartTime()),
                        Formats.time(p.getTimeSlot().getEndTime())))
                .toList();
    }

    @Transactional
    public void update(Integer id, Object value, Integer ownerId) {
        BigDecimal price = Values.decimal(value);
        if (price == null || price.signum() <= 0 || price.compareTo(MAX_PRICE) > 0) {
            throw ApiException.badRequest("Giá không hợp lệ");
        }
        prices.findByIdAndCourtOwnerId(id, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Không có quyền cập nhật giá này"))
                .setPrice(price.setScale(2, RoundingMode.HALF_UP));
    }

    @Transactional
    public void delete(Integer id, Integer ownerId) {
        prices.delete(prices.findByIdAndCourtOwnerId(id, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Không có quyền xóa giá này")));
    }

    @Transactional
    public void deleteByTimeSlot(Integer courtId, Integer slotId, Integer ownerId) {
        List<CourtPrice> found = prices.findByCourtIdAndTimeSlotIdAndCourtOwnerId(courtId, slotId, ownerId);
        if (found.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy giá thuộc sân của bạn");
        }
        prices.deleteAll(found);
    }
}
