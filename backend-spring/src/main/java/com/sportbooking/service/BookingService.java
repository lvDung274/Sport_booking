package com.sportbooking.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.sportbooking.entity.Booking;
import com.sportbooking.entity.Court;
import com.sportbooking.entity.CourtPrice;
import com.sportbooking.entity.Payment;
import com.sportbooking.entity.enums.BookingStatus;
import com.sportbooking.entity.enums.PaymentMethod;
import com.sportbooking.entity.enums.PaymentStatus;
import com.sportbooking.entity.enums.ScheduleStatus;
import com.sportbooking.exception.ApiException;
import com.sportbooking.repository.BookingRepository;
import com.sportbooking.repository.CourtPriceRepository;
import com.sportbooking.repository.CourtRepository;
import com.sportbooking.repository.CourtScheduleRepository;
import com.sportbooking.repository.PaymentRepository;
import com.sportbooking.repository.TimeSlotRepository;
import com.sportbooking.repository.UserRepository;
import com.sportbooking.util.Deposits;
import com.sportbooking.util.Formats;
import com.sportbooking.util.Values;
import java.math.BigDecimal;
import java.time.LocalDate;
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

    private final BookingRepository bookings;
    private final PaymentRepository payments;
    private final CourtRepository courts;
    private final CourtScheduleRepository schedules;
    private final CourtPriceRepository prices;
    private final TimeSlotRepository slots;
    private final UserRepository users;

    public BookingService(BookingRepository bookings, PaymentRepository payments, CourtRepository courts,
            CourtScheduleRepository schedules, CourtPriceRepository prices, TimeSlotRepository slots,
            UserRepository users) {
        this.bookings = bookings;
        this.payments = payments;
        this.courts = courts;
        this.schedules = schedules;
        this.prices = prices;
        this.slots = slots;
        this.users = users;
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
        if (date.isBefore(LocalDate.now())) {
            throw ApiException.badRequest("Không thể đặt sân cho ngày đã qua");
        }

        // The row lock makes concurrent bookings of this court wait for each other
        Court court = courts.findForUpdate(courtId, CourtQueryService.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sân đang hoạt động"));
        int capacity = Math.max(1, court.getQuantity());
        if (quantity > capacity) {
            throw ApiException.badRequest("Số lượng đặt vượt quá sức chứa (" + capacity + " sân)");
        }

        boolean open = schedules.findByCourtIdAndScheduleDateAndTimeSlotId(courtId, date, slotId)
                .map(s -> s.getStatus() == ScheduleStatus.OPEN).orElse(false);
        if (!open) {
            throw ApiException.badRequest("Sân hiện không mở cửa vào khung giờ này");
        }

        long remaining = capacity - bookings.bookedQuantity(courtId, date, slotId, CourtQueryService.OCCUPYING);
        if (quantity > remaining) {
            throw ApiException.badRequest(remaining <= 0 ? "Rất tiếc, khung giờ này đã hết sân"
                    : "Chỉ còn " + remaining + " sân trống trong khung giờ này");
        }

        BigDecimal unitPrice = prices
                .findByCourtIdAndTimeSlotIdAndDayOfWeek(courtId, slotId, CourtQueryService.dayOfWeek(date))
                .map(CourtPrice::getPrice)
                .orElseThrow(() -> ApiException.badRequest("Chưa cấu hình giá cho khung giờ này"));
        BigDecimal total = unitPrice.multiply(BigDecimal.valueOf(quantity));

        Booking booking = new Booking();
        booking.setUser(users.getReferenceById(userId));
        booking.setCourt(court);
        booking.setTimeSlot(slots.getReferenceById(slotId));
        booking.setBookingDate(date);
        booking.setQuantity(quantity);
        booking.setTotalPrice(total);
        booking.setStatus(BookingStatus.PENDING);
        bookings.save(booking);

        boolean online = method == PaymentMethod.VNPAY;
        BigDecimal deposit = online ? Deposits.deposit(total) : total;

        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setUser(booking.getUser());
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
        return new BookingDetail(b.getId(), Formats.date(b.getBookingDate()), Formats.decimal(b.getTotalPrice()),
                b.getStatus(), b.getQuantity(), b.getCourt().getName(), b.getCourt().getImageUrl(),
                Formats.time(b.getTimeSlot().getStartTime()), Formats.time(b.getTimeSlot().getEndTime()),
                p.getStatus(), p.getMethod(), Formats.decimal(p.getAmount()), p.getTransactionCode(),
                Formats.dateTime(p.getPaidAt()));
    }

    @Transactional(readOnly = true)
    public List<HistoryItem> history(Integer userId) {
        List<Booking> mine = bookings.findByUserIdOrderByBookingDateDescTimeSlotStartTimeDescIdAsc(userId);
        Map<Integer, Payment> paid = paymentsOf(mine);
        return mine.stream().map(b -> {
            Payment p = paid.getOrDefault(b.getId(), noPayment());
            return new HistoryItem(b.getId(), b.getCourt().getId(), b.getTimeSlot().getId(),
                    Formats.date(b.getBookingDate()), Formats.decimal(b.getTotalPrice()), b.getStatus(),
                    b.getQuantity(), b.getCourt().getName(), Formats.time(b.getTimeSlot().getStartTime()),
                    Formats.time(b.getTimeSlot().getEndTime()), p.getStatus(), p.getMethod(),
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
        List<Booking> all = bookings.findByCourtOwnerIdOrderByBookingDateDescTimeSlotStartTimeDescIdAsc(ownerId);
        Map<Integer, Payment> paid = paymentsOf(all);
        LocalDate today = LocalDate.now();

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

        List<OwnerBooking> items = all.stream().map(b -> {
            Payment p = paid.getOrDefault(b.getId(), noPayment());
            boolean auto = p.getStatus() == PaymentStatus.PAID && p.getMethod() == PaymentMethod.VNPAY;
            return new OwnerBooking(b.getId(), Formats.date(b.getBookingDate()), Formats.decimal(b.getTotalPrice()),
                    b.getStatus(), b.getQuantity(), b.getUser().getName(), b.getUser().getEmail(),
                    b.getCourt().getName(), Formats.time(b.getTimeSlot().getStartTime()),
                    Formats.time(b.getTimeSlot().getEndTime()), p.getStatus(), p.getMethod(),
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
        Booking booking = bookings.lockByIdAndOwnerId(id, ownerId)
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

    private Map<Integer, Payment> paymentsOf(List<Booking> list) {
        return payments.findByBookingIdIn(list.stream().map(Booking::getId).toList()).stream()
                .collect(Collectors.toMap(p -> p.getBooking().getId(), p -> p));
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
