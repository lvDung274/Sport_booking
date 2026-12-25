package com.sportbooking.booking.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.sportbooking.booking.entity.Booking;
import com.sportbooking.booking.entity.Payment;
import com.sportbooking.booking.entity.enums.BookingStatus;
import com.sportbooking.booking.entity.enums.PaymentMethod;
import com.sportbooking.booking.entity.enums.PaymentStatus;
import com.sportbooking.booking.exception.ApiException;
import com.sportbooking.booking.repository.BookingRepository;
import com.sportbooking.booking.repository.PaymentRepository;
import com.sportbooking.booking.util.Deposits;
import com.sportbooking.booking.util.Formats;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    public record StartedPayment(Integer bookingId, Number totalPrice, Number depositAmount, Number remainingAmount,
            double depositRate, Number amount, PaymentMethod paymentMethod, PaymentStatus paymentStatus,
            String transactionCode, String payUrl) {
    }

    public record StartResponse(String message, StartedPayment payment) {
    }

    public record StatusResponse(Integer bookingId, Number totalPrice, Number depositAmount, Number remainingAmount,
            double depositRate, Number amount, PaymentMethod paymentMethod, String transactionCode,
            PaymentStatus paymentStatus, BookingStatus bookingStatus, String paidAt, boolean paid,
            boolean depositPaid, boolean autoConfirmed) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ReturnResponse(Integer bookingId, boolean success, Number totalPrice, Number depositAmount,
            Number remainingAmount, String responseCode, String message) {
    }

    /** Field names are dictated by VNPay. */
    public record IpnResponse(@JsonProperty("RspCode") String code, @JsonProperty("Message") String message) {
    }

    private final PaymentRepository payments;
    private final BookingRepository bookings;
    private final VnpayService vnpay;

    public PaymentService(PaymentRepository payments, BookingRepository bookings, VnpayService vnpay) {
        this.payments = payments;
        this.bookings = bookings;
        this.vnpay = vnpay;
    }

    @Transactional
    public StartResponse start(Integer bookingId, Integer userId, String ip) {
        if (!vnpay.isConfigured()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, VnpayService.UNAVAILABLE);
        }
        Booking booking = bookings.lockByIdAndUserId(bookingId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn đặt sân"));
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw ApiException.badRequest("Không thể thanh toán đơn đã hủy");
        }
        Payment payment = payments.findByBookingId(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy thanh toán"));
        if (payment.getStatus() == PaymentStatus.PAID) {
            throw ApiException.badRequest("Đơn này đã cọc online");
        }

        BigDecimal deposit = depositOf(payment);
        VnpayService.PaymentUrl url = vnpay.createPaymentUrl(bookingId, deposit,
                "Coc 30 phan tram dat san " + bookingId, ip);

        payment.setMethod(PaymentMethod.VNPAY);
        payment.setAmount(deposit);
        payment.setStatus(PaymentStatus.PENDING);
        payment.setTransactionCode(url.transactionCode());
        payment.setPaidAt(null);

        BigDecimal total = booking.getTotalPrice();
        return new StartResponse("Thanh toán cọc 30% qua VNPay", new StartedPayment(bookingId, Formats.number(total),
                Formats.number(deposit), Formats.number(Deposits.remaining(total, deposit)), Deposits.RATE,
                url.amount(), PaymentMethod.VNPAY, PaymentStatus.PENDING, url.transactionCode(), url.payUrl()));
    }

    @Transactional(readOnly = true)
    public StatusResponse status(Integer bookingId, Integer userId) {
        Payment payment = payments.findByBookingId(bookingId)
                .filter(p -> p.getUserId().equals(userId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy thanh toán"));
        Booking booking = payment.getBooking();
        BigDecimal total = booking.getTotalPrice();
        BigDecimal deposit = depositOf(payment);
        boolean paid = payment.getStatus() == PaymentStatus.PAID;
        return new StatusResponse(bookingId, Formats.number(total), Formats.number(deposit),
                Formats.number(Deposits.remaining(total, deposit)), Deposits.RATE, Formats.number(deposit),
                payment.getMethod(), payment.getTransactionCode(), payment.getStatus(), booking.getStatus(),
                Formats.isoUtc(payment.getPaidAt()), paid, paid && payment.getMethod() == PaymentMethod.VNPAY,
                paid && booking.getStatus() == BookingStatus.CONFIRMED);
    }

    /** Browser return from VNPay. */
    @Transactional
    public ReturnResponse processReturn(Map<String, String> query, Integer userId) {
        if (!vnpay.verify(query)) {
            throw ApiException.badRequest("Chữ ký VNPay không hợp lệ");
        }
        Payment payment = payments.findByTransactionCode(query.get("vnp_TxnRef"))
                .filter(p -> p.getBooking().getUserId().equals(userId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn thanh toán"));

        boolean success = "00".equals(query.get("vnp_ResponseCode"));
        if (success) {
            if (!amountMatches(payment, query)) {
                throw ApiException.badRequest("Số tiền thanh toán không khớp");
            }
            markPaid(payment);
        }
        BigDecimal total = payment.getBooking().getTotalPrice();
        BigDecimal deposit = payment.getAmount();
        String failure = query.getOrDefault("vnp_Message", "");
        return new ReturnResponse(payment.getBooking().getId(), success, Formats.number(total),
                Formats.number(deposit), Formats.number(Deposits.remaining(total, deposit)),
                query.get("vnp_ResponseCode"),
                success ? "Đã cọc online 30% thành công. Đơn đã được tự động xác nhận."
                        : failure.isEmpty() ? "Thanh toán chưa thành công" : failure);
    }

    /** Server-to-server notification. The signature has already been checked. */
    @Transactional
    public IpnResponse processIpn(Map<String, String> query) {
        Payment payment = payments.findByTransactionCode(query.get("vnp_TxnRef")).orElse(null);
        if (payment == null) {
            return new IpnResponse("01", "Order not found");
        }
        if ("00".equals(query.get("vnp_ResponseCode"))) {
            if (!amountMatches(payment, query)) {
                return new IpnResponse("04", "Invalid amount");
            }
            markPaid(payment);
        }
        return new IpnResponse("00", "Confirm Success");
    }

    /** VNPay sends the amount multiplied by 100. */
    private static boolean amountMatches(Payment payment, Map<String, String> query) {
        try {
            return payment.getAmount() != null && new BigDecimal(query.getOrDefault("vnp_Amount", ""))
                    .compareTo(payment.getAmount().movePointRight(2)) == 0;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    /** Safe to call more than once. */
    private void markPaid(Payment payment) {
        if (payment.getStatus() != PaymentStatus.PAID) {
            payment.setStatus(PaymentStatus.PAID);
            payment.setMethod(PaymentMethod.VNPAY);
            payment.setPaidAt(LocalDateTime.now());
        }
        Booking booking = payment.getBooking();
        if (booking.getStatus() == BookingStatus.PENDING) {
            booking.setStatus(BookingStatus.CONFIRMED);
        }
    }

    private static BigDecimal depositOf(Payment payment) {
        BigDecimal stored = payment.getAmount();
        if (payment.getMethod() == PaymentMethod.VNPAY && stored != null && stored.signum() > 0) {
            return stored;
        }
        return Deposits.deposit(payment.getBooking().getTotalPrice());
    }
}
