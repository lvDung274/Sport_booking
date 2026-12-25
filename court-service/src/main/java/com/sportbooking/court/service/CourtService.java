package com.sportbooking.court.service;

import com.sportbooking.court.dto.CourtForm;
import com.sportbooking.court.dto.CourtResponse;
import com.sportbooking.court.entity.Address;
import com.sportbooking.court.entity.Court;
import com.sportbooking.court.entity.CourtType;
import com.sportbooking.court.exception.ApiException;
import com.sportbooking.court.repository.AddressRepository;
import com.sportbooking.court.repository.CourtRepository;
import com.sportbooking.court.repository.CourtTypeRepository;
import com.sportbooking.court.client.BookingGateway;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

@Service
public class CourtService {

    private static final Pattern LEADING_NUMBER = Pattern.compile("^\\s*(\\d{1,6})");

    private final CourtRepository courts;
    private final CourtTypeRepository courtTypes;
    private final AddressRepository addresses;
    private final BookingGateway bookings;
    private final ImageStorageService images;
    private final TransactionTemplate transaction;

    public CourtService(CourtRepository courts, CourtTypeRepository courtTypes, AddressRepository addresses,
            BookingGateway bookings, ImageStorageService images, TransactionTemplate transaction) {
        this.courts = courts;
        this.courtTypes = courtTypes;
        this.addresses = addresses;
        this.bookings = bookings;
        this.images = images;
        this.transaction = transaction;
    }

    @Transactional(readOnly = true)
    public List<CourtResponse> findByOwner(Integer ownerId) {
        return courts.findByOwnerIdOrderById(ownerId).stream().map(CourtResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CourtResponse findById(Integer id) {
        return courts.findById(id).map(CourtResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sân"));
    }

    // Files are written outside the database transaction, so they are cleaned up by hand on failure.

    public Integer create(CourtForm form, MultipartFile image, Integer ownerId) {
        String imageUrl = hasFile(image) ? images.store(image) : "";
        try {
            return transaction.execute(status -> {
                CourtType type = requireCourtType(form);
                requireName(form);
                if (courts.existsDuplicate(ownerId, form.courtName(), text(form.province()), text(form.district()),
                        text(form.ward()), text(form.street()))) {
                    throw ApiException.badRequest("Sân đã tồn tại");
                }
                Address address = new Address();
                fill(address, form);
                addresses.save(address);

                Court court = new Court();
                court.setOwnerId(ownerId);
                court.setAddress(address);
                court.setImageUrl(imageUrl);
                fill(court, form, type);
                return courts.save(court).getId();
            });
        } catch (RuntimeException ex) {
            images.delete(imageUrl);
            throw ex;
        }
    }

    public void update(Integer id, CourtForm form, MultipartFile image, Integer ownerId) {
        String newImage = hasFile(image) ? images.store(image) : null;
        String replaced;
        try {
            replaced = transaction.execute(status -> {
                Court court = requireOwned(id, ownerId);
                CourtType type = requireCourtType(form);
                requireName(form);
                String previous = court.getImageUrl();
                if (newImage != null) {
                    court.setImageUrl(newImage);
                }
                fill(court, form, type);
                fill(court.getAddress(), form);
                return newImage == null ? null : previous;
            });
        } catch (RuntimeException ex) {
            images.delete(newImage);
            throw ex;
        }
        images.delete(replaced);
    }

    public void delete(Integer id, Integer ownerId) {
        String imageUrl = transaction.execute(status -> {
            Court court = requireOwned(id, ownerId);
            courts.delete(court); // slots, prices and schedules are removed by ON DELETE CASCADE
            courts.flush();
            // last step: if booking-service is unavailable the whole deletion is rolled back
            bookings.deleteCourtData(id);
            return court.getImageUrl();
        });
        images.delete(imageUrl);
    }

    private Court requireOwned(Integer id, Integer ownerId) {
        Court court = courts.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tồn tại"));
        if (!court.getOwnerId().equals(ownerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Không có quyền");
        }
        return court;
    }

    private CourtType requireCourtType(CourtForm form) {
        Integer typeId = leadingNumber(form.courtTypeId());
        if (typeId == null) {
            throw ApiException.badRequest("Loại sân không hợp lệ");
        }
        return courtTypes.findById(typeId)
                .orElseThrow(() -> ApiException.badRequest("Loại sân không hợp lệ"));
    }

    private static void requireName(CourtForm form) {
        if (text(form.courtName()).isBlank()) {
            throw ApiException.badRequest("Vui lòng nhập tên sân");
        }
        if (form.courtName().length() > 100 || text(form.province()).length() > 100
                || text(form.district()).length() > 100 || text(form.ward()).length() > 100
                || text(form.street()).length() > 255) {
            throw ApiException.badRequest("Thông tin sân quá dài");
        }
    }

    private static void fill(Court court, CourtForm form, CourtType type) {
        Integer quantity = leadingNumber(form.courtQuantity());
        court.setName(form.courtName());
        court.setDescription(text(form.description()));
        court.setCourtType(type);
        court.setQuantity(quantity == null ? 1 : Math.max(1, quantity));
    }

    private static void fill(Address address, CourtForm form) {
        address.setProvince(text(form.province()));
        address.setDistrict(text(form.district()));
        address.setWard(text(form.ward()));
        address.setStreet(text(form.street()));
        address.setLatitude(coordinate(form.latitude(), 90));
        address.setLongitude(coordinate(form.longitude(), 180));
    }

    private static BigDecimal coordinate(String value, int limit) {
        if (text(value).isBlank()) {
            return null;
        }
        try {
            BigDecimal number = new BigDecimal(value.trim());
            if (number.abs().compareTo(BigDecimal.valueOf(limit)) <= 0) {
                BigDecimal rounded = number.setScale(8, RoundingMode.HALF_UP);
                // latitude is NUMERIC(10,8): at most two digits before the decimal point
                if (limit > 90 || rounded.abs().compareTo(BigDecimal.valueOf(100)) < 0) {
                    return rounded;
                }
            }
        } catch (NumberFormatException ex) {
            // reported below
        }
        throw ApiException.badRequest("Tọa độ không hợp lệ");
    }

    private static Integer leadingNumber(String value) {
        Matcher matcher = LEADING_NUMBER.matcher(text(value));
        return matcher.find() ? Integer.valueOf(matcher.group(1)) : null;
    }

    private static boolean hasFile(MultipartFile file) {
        return file != null && !file.isEmpty();
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }
}
