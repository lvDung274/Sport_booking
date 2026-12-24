package com.sportbooking.service;

import com.sportbooking.entity.Booking;
import com.sportbooking.entity.Review;
import com.sportbooking.entity.enums.BookingStatus;
import com.sportbooking.exception.ApiException;
import com.sportbooking.repository.BookingRepository;
import com.sportbooking.repository.ReviewRepository;
import com.sportbooking.util.Formats;
import com.sportbooking.util.Values;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewService {

    public record ReviewItem(Integer reviewId, Integer rating, String comment, String createdAt, String customerName,
            String bookingDate, String startTime, String endTime) {
    }

    public record ReviewSummary(long reviewCount, Number averageRating) {
    }

    public record CourtReviews(ReviewSummary summary, List<ReviewItem> reviews) {
    }

    public record EligibleBooking(Integer bookingId, String bookingDate, String startTime, String endTime,
            Integer reviewId) {
    }

    public record Eligibility(boolean canReview, long reviewedCount, EligibleBooking booking) {
    }

    private static final List<BookingStatus> REVIEWABLE = List.of(BookingStatus.CONFIRMED, BookingStatus.COMPLETED);
    private static final String ALREADY_REVIEWED = "Đơn đặt sân này đã được đánh giá";

    private final ReviewRepository reviews;
    private final BookingRepository bookings;

    public ReviewService(ReviewRepository reviews, BookingRepository bookings) {
        this.reviews = reviews;
        this.bookings = bookings;
    }

    @Transactional(readOnly = true)
    public CourtReviews ofCourt(Integer courtId) {
        ReviewRepository.Stats stats = reviews.statsOf(courtId);
        BigDecimal average = BigDecimal.valueOf(stats.getAverage() == null ? 0 : stats.getAverage())
                .setScale(1, RoundingMode.HALF_UP);
        List<ReviewItem> items = reviews.findByCourtIdOrderByCreatedAtDesc(courtId).stream()
                .map(r -> new ReviewItem(r.getId(), r.getRating(), r.getComment(), Formats.dateTime(r.getCreatedAt()),
                        r.getUser().getName(), Formats.date(r.getBooking().getBookingDate()),
                        Formats.time(r.getBooking().getTimeSlot().getStartTime()),
                        Formats.time(r.getBooking().getTimeSlot().getEndTime())))
                .toList();
        return new CourtReviews(new ReviewSummary(stats.getTotal(), Formats.number(average)), items);
    }

    @Transactional(readOnly = true)
    public Eligibility eligibility(Integer courtId, Integer userId) {
        Map<Integer, Integer> reviewByBooking = reviews.findByCourtIdOrderByCreatedAtDesc(courtId).stream()
                .filter(r -> r.getUser().getId().equals(userId))
                .collect(Collectors.toMap(r -> r.getBooking().getId(), Review::getId));
        List<Booking> mine = bookings
                .findByCourtIdAndUserIdAndStatusInOrderByBookingDateDescTimeSlotStartTimeDescIdAsc(courtId, userId, REVIEWABLE);
        EligibleBooking next = mine.stream()
                .filter(b -> !reviewByBooking.containsKey(b.getId()))
                .findFirst()
                .map(b -> new EligibleBooking(b.getId(), Formats.date(b.getBookingDate()),
                        Formats.time(b.getTimeSlot().getStartTime()), Formats.time(b.getTimeSlot().getEndTime()), null))
                .orElse(null);
        long reviewed = mine.stream().filter(b -> reviewByBooking.containsKey(b.getId())).count();
        return new Eligibility(next != null, reviewed, next);
    }

    public void create(Integer courtId, Map<String, Object> request, Integer userId) {
        Integer bookingId = Values.integer(request.get("bookingId"));
        Integer rating = Values.integer(request.get("rating"));
        String comment = Values.text(request.get("comment"));

        if (bookingId == null || rating == null || rating < 1 || rating > 5) {
            throw ApiException.badRequest("Vui lòng chọn đơn đã đặt và số sao hợp lệ");
        }
        if (comment.length() > 1000) {
            throw ApiException.badRequest("Nội dung đánh giá tối đa 1000 ký tự");
        }
        Booking booking = bookings.findByIdAndUserId(bookingId, userId)
                .filter(b -> b.getCourt().getId().equals(courtId) && REVIEWABLE.contains(b.getStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Chỉ khách đã đặt sân mới được đánh giá"));
        if (reviews.existsByUserIdAndBookingId(userId, bookingId)) {
            throw ApiException.badRequest(ALREADY_REVIEWED);
        }

        Review review = new Review();
        review.setUser(booking.getUser());
        review.setCourt(booking.getCourt());
        review.setBooking(booking);
        review.setRating(rating);
        review.setComment(comment.isEmpty() ? null : comment);
        try {
            reviews.saveAndFlush(review);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.badRequest(ALREADY_REVIEWED);
        }
    }
}
