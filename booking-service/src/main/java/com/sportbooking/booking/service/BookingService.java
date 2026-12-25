package com.sportbooking.booking.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.sportbooking.booking.client.AuthClient;
import com.sportbooking.booking.client.CourtClient;
import com.sportbooking.booking.client.Directory;
import com.sportbooking.booking.entity.Booking;
import com.sportbooking.booking.entity.Payment;
import com.sportbooking.booking.entity.enums.BookingStatus;
import com.sportbooking.booking.entity.enums.PaymentMethod;
import com.sportbooking.booking.entity.enums.PaymentStatus;
import com.sportbooking.booking.entity.enums.ScheduleStatus;
import com.sportbooking.booking.exception.ApiException;
import com.sportbooking.booking.repository.BookingRepository;
import com.sportbooking.booking.repository.PaymentRepository;
import com.sportbooking.booking.util.Deposits;
import com.sportbooking.booking.util.Formats;
import com.sportbooking.booking.util.Values;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CreatedBooking(String message, Integer bookingId, BookingStatus status, int quantity,
            Number totalPrice, Number depositAmount, Number remainingAmount, Double depositRate) {
    }

    public record BookingDetail(Integer bookingId, String bookingDate, String totalPrice, BookingStatus status,
            Integer quantity, String courtName, String imageUrl, String startTime, String endTime,
            PaymentStatus paymentStatus, PaymentMethod paymentMethod, String amount, String transactionCode,
            String paidAt) {
    }

    public record HistoryItem(Integer bookingId, Integer courtId, Integer timeSlotId, String bookingDate,
            String totalPrice, BookingStatus status, Integer quantity, String courtName, String startTime,
            String endTime, PaymentStatus paymentStatus, PaymentMethod paymentMethod, String amount,
            String transactionCode, String paidAt) {
    }

    public record OwnerBooking(Integer bookingId, String bookingDate, String totalPrice, BookingStatus status,
            Integer quantity, String customerName, String customerEmail, String courtName, String startTime,
            String endTime, PaymentStatus paymentStatus, PaymentMethod paymentMethod, String amount,
            String transactionCode, String paidAt, int autoConfirmed) {
    }

    public record Summary(int totalBookings, int pendingBookings, int confirmedBookings, int completedBookings,
            int cancelledBookings, int paidBookings, int todayBookings, Number revenueToday, Number totalRevenue,
            Number onlineDepositRevenue) {
    }

    public record OwnerBookings(List<OwnerBooking> bookings, Summary summary) {
    }

    public static final String ACTIVE_COURT = "HoatDong";

    /** Statuses that occupy a court. */
    public static final List<BookingStatus> OCCUPYING =
            List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED, BookingStatus.COMPLETED);

    /** Courts are in Vietnam, whatever time zone the server runs in. */
    static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private final BookingRepository bookings;
    private final PaymentRepository payments;
    private final Directory directory;

    public BookingService(BookingRepository bookings, PaymentRepository payments, Directory directory) {
        this.bookings = bookings;
        this.payments = payments;
        this.directory = directory;
    }

    @Transactional
    public CreatedBooking create(Map<String, Object> request, Integer userId) {
        Integer courtId = Values.integer(request.get("courtId"));
        Integer slotId = Values.integer(request.get("timeSlotId"));
        PaymentMethod method = "vnpay".equals(Values.text(request.get("paymentMethod")))
                ? PaymentMethod.VNPAY : PaymentMethod.AT_COURT;
        Integer requested = Values.integer(request.get("quantity"));
        int quantity = requested == null ? 1 : Math.max(1, requested);

        if (courtId == null || slotId == null || Values.text(request.get("bookingDate")).isEmpty()) {
            throw ApiException.badRequest("Thiếu thông tin đặt sân");
        }
        LocalDate date = Values.date(request.get("bookingDate"));
        if (date == null) {
            throw ApiException.badRequest("Ngày đặt không hợp lệ");
        }
        if (date.isBefore(LocalDate.now(VIETNAM))) {
            throw ApiException.badRequest("Không thể đặt sân cho ngày đã qua");
        }

        CourtClient.CourtInfo court = directory.court(courtId)
                .filter(c -> ACTIVE_COURT.equals(c.status()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sân đang hoạt động"));
        int capacity = court.capacity();
        if (quantity > capacity) {
            throw ApiException.badRequest("Số lượng đặt vượt quá sức chứa (" + capacity + " sân)");
        }

        CourtClient.SlotInfo slot = directory.slots(courtId, date).stream()
                .filter(x -> x.timeSlotId().equals(slotId)
                        && ScheduleStatus.OPEN.getValue().equals(x.scheduleStatus()))
                .findFirst()
                .orElseThrow(() -> ApiException.badRequest("Sân hiện không mở cửa vào khung giờ này"));

        if (hasStarted(date, LocalTime.parse(slot.startTime()))) {
            throw ApiException.badRequest("Khung giờ này đã bắt đầu, vui lòng chọn khung giờ khác");
        }

        // Held until commit: the count below and the insert cannot be interleaved with another booking
        bookings.lockCourt(courtId);
        long remaining = capacity - bookings.bookedQuantity(courtId, date, slotId, OCCUPYING);
        if (quantity > remaining) {
            throw new ApiException(HttpStatus.CONFLICT, remaining <= 0 ? "Rất tiếc, khung giờ này đã hết sân"
                    : "Chỉ còn " + remaining + " sân trống trong khung giờ này");
        }

        BigDecimal unitPrice = slot.price();
        if (unitPrice == null) {
            throw ApiException.badRequest("Chưa cấu hình giá cho khung giờ này");
        }
        BigDecimal total = unitPrice.multiply(BigDecimal.valueOf(quantity));

        Booking booking = new Booking();
        booking.setUserId(userId);
        booking.setCourtId(courtId);
        booking.setTimeSlotId(slotId);
        booking.setStartTime(LocalTime.parse(slot.startTime()));
        booking.setEndTime(LocalTime.parse(slot.endTime()));
        booking.setBookingDate(date);
        booking.setQuantity(quantity);
        booking.setTotalPrice(total);
        booking.setStatus(BookingStatus.PENDING);
        bookings.save(booking);

        boolean online = method == PaymentMethod.VNPAY;
        BigDecimal deposit = online ? Deposits.deposit(total) : total;

        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setUserId(userId);
        payment.setAmount(deposit);
        payment.setMethod(method);
        payment.setStatus(PaymentStatus.UNPAID);
        payments.save(payment);

        return new CreatedBooking(online ? "Đặt sân thành công! Vui lòng cọc 30% online qua VNPay."
                : "Đặt sân thành công! Vui lòng chờ xác nhận.",
                booking.getId(), booking.getStatus(), quantity, Formats.number(total),
                online ? Formats.number(deposit) : null,
                online ? Formats.number(Deposits.remaining(total, deposit)) : null,
                online ? Deposits.RATE : null);
    }

    @Transactional(readOnly = true)
    public BookingDetail detail(Integer id, Integer userId) {
        Booking b = bookings.findByIdAndUserId(id, userId).orElseThrow(BookingService::notFound);
        Payment p = payments.findByBookingId(id).orElseGet(BookingService::noPayment);
        CourtClient.CourtInfo court = directory.courtsForDisplay(List.of(b.getCourtId())).get(b.getCourtId());
        return new BookingDetail(b.getId(), Formats.date(b.getBookingDate()), Formats.decimal(b.getTotalPrice()),
                b.getStatus(), b.getQuantity(), nameOf(court), court == null ? "" : court.imageUrl(),
                Formats.time(b.getStartTime()), Formats.time(b.getEndTime()),
                p.getStatus(), p.getMethod(), Formats.decimal(p.getAmount()), p.getTransactionCode(),
                Formats.dateTime(p.getPaidAt()));
    }

    @Transactional(readOnly = true)
    public List<HistoryItem> history(Integer userId) {
        List<Booking> mine = bookings.findByUserIdOrderByBookingDateDescStartTimeDescIdAsc(userId);
        Map<Integer, Payment> paid = paymentsOf(mine);
        Map<Integer, CourtClient.CourtInfo> courts = directory
                .courtsForDisplay(mine.stream().map(Booking::getCourtId).toList());
        return mine.stream().map(b -> {
            Payment p = paid.getOrDefault(b.getId(), noPayment());
            return new HistoryItem(b.getId(), b.getCourtId(), b.getTimeSlotId(),
                    Formats.date(b.getBookingDate()), Formats.decimal(b.getTotalPrice()), b.getStatus(),
                    b.getQuantity(), nameOf(courts.get(b.getCourtId())), Formats.time(b.getStartTime()),
                    Formats.time(b.getEndTime()), p.getStatus(), p.getMethod(),
                    Formats.decimal(p.getAmount()), p.getTransactionCode(), Formats.dateTime(p.getPaidAt()));
        }).toList();
    }

    @Transactional
    public void cancel(Integer id, Integer userId) {
        Booking booking = bookings.lockByIdAndUserId(id, userId).orElseThrow(BookingService::notFound);
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw ApiException.badRequest("Chỉ có thể hủy đơn đang chờ xác nhận");
        }
        booking.setStatus(BookingStatus.CANCELLED);
        // Money already received stays recorded; only unfinished payments are reset
        payments.findByBookingId(id)
                .filter(p -> p.getStatus() != PaymentStatus.PAID)
                .ifPresent(p -> p.setStatus(PaymentStatus.UNPAID));
    }

    @Transactional(readOnly = true)
    public OwnerBookings ownerBookings(Integer ownerId) {
        List<Integer> owned = directory.courtIdsOf(ownerId);
        List<Booking> all = owned.isEmpty() ? List.of()
                : bookings.findByCourtIdInOrderByBookingDateDescStartTimeDescIdAsc(owned);
        Map<Integer, Payment> paid = paymentsOf(all);
        LocalDate today = LocalDate.now(VIETNAM);

        int pending = 0;
        int confirmed = 0;
        int completed = 0;
        int cancelled = 0;
        int paidCount = 0;
        int todayCount = 0;
        BigDecimal revenueToday = BigDecimal.ZERO;
        BigDecimal revenue = BigDecimal.ZERO;
        BigDecimal onlineDeposit = BigDecimal.ZERO;
        for (Booking b : all) {
            Payment p = paid.getOrDefault(b.getId(), noPayment());
            BigDecimal total = b.getTotalPrice() == null ? BigDecimal.ZERO : b.getTotalPrice();
            boolean isCancelled = b.getStatus() == BookingStatus.CANCELLED;
            boolean isPaid = p.getStatus() == PaymentStatus.PAID;
            boolean isToday = today.equals(b.getBookingDate());
            pending += b.getStatus() == BookingStatus.PENDING ? 1 : 0;
            confirmed += b.getStatus() == BookingStatus.CONFIRMED ? 1 : 0;
            completed += b.getStatus() == BookingStatus.COMPLETED ? 1 : 0;
            cancelled += isCancelled ? 1 : 0;
            paidCount += isPaid ? 1 : 0;
            todayCount += isToday ? 1 : 0;
            if (!isCancelled) {
                revenue = revenue.add(total);
                if (isToday) {
                    revenueToday = revenueToday.add(total);
                }
            }
            if (isPaid && p.getMethod() == PaymentMethod.VNPAY && p.getAmount() != null) {
                onlineDeposit = onlineDeposit.add(p.getAmount());
            }
        }

        Map<Integer, CourtClient.CourtInfo> courts = directory.courtsForDisplay(owned);
        Map<Integer, AuthClient.UserInfo> customers = directory.users(all.stream().map(Booking::getUserId).toList());
        List<OwnerBooking> items = all.stream().map(b -> {
            Payment p = paid.getOrDefault(b.getId(), noPayment());
            boolean auto = p.getStatus() == PaymentStatus.PAID && p.getMethod() == PaymentMethod.VNPAY;
            return new OwnerBooking(b.getId(), Formats.date(b.getBookingDate()), Formats.decimal(b.getTotalPrice()),
                    b.getStatus(), b.getQuantity(),
                    customers.containsKey(b.getUserId()) ? customers.get(b.getUserId()).name() : "",
                    customers.containsKey(b.getUserId()) ? customers.get(b.getUserId()).email() : "",
                    nameOf(courts.get(b.getCourtId())), Formats.time(b.getStartTime()), Formats.time(b.getEndTime()), p.getStatus(), p.getMethod(),
                    Formats.decimal(p.getAmount()), p.getTransactionCode(), Formats.dateTime(p.getPaidAt()),
                    auto ? 1 : 0);
        }).toList();

        return new OwnerBookings(items, new Summary(all.size(), pending, confirmed, completed, cancelled, paidCount,
                todayCount, Formats.number(revenueToday), Formats.number(revenue), Formats.number(onlineDeposit)));
    }

    @Transactional
    public void updateStatus(Integer id, String value, Integer ownerId) {
        BookingStatus next = BookingStatus.fromValue(value)
                .filter(s -> s != BookingStatus.PENDING)
                .orElseThrow(() -> ApiException.badRequest("Trạng thái không hợp lệ"));
        List<Integer> owned = directory.courtIdsOf(ownerId);
        Booking booking = bookings.lockById(id)
                .filter(b -> owned.contains(b.getCourtId()))
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Bạn không có quyền quản lý đơn này"));
        boolean allowed = switch (booking.getStatus()) {
            case PENDING -> next == BookingStatus.CONFIRMED || next == BookingStatus.CANCELLED;
            case CONFIRMED -> next == BookingStatus.COMPLETED;
            default -> false;
        };
        if (!allowed) {
            throw ApiException.badRequest("Không thể chuyển trạng thái đơn theo thao tác này");
        }
        booking.setStatus(next);
    }

    /** A slot can no longer be booked once its start time is reached. */
    static boolean hasStarted(LocalDate date, LocalTime start) {
        return !date.atTime(start).isAfter(LocalDateTime.now(VIETNAM));
    }

    private Map<Integer, Payment> paymentsOf(List<Booking> list) {
        return payments.findByBookingIdIn(list.stream().map(Booking::getId).toList()).stream()
                .collect(Collectors.toMap(p -> p.getBooking().getId(), p -> p));
    }

    private static String nameOf(CourtClient.CourtInfo court) {
        return court == null ? "" : court.name();
    }

    /** Stands in for a missing payment row (LEFT JOIN). */
    private static Payment noPayment() {
        Payment payment = new Payment();
        payment.setStatus(null);
        payment.setMethod(null);
        return payment;
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn đặt sân");
    }
}
