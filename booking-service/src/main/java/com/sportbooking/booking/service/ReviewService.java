package com.sportbooking.booking.service;

import com.sportbooking.booking.client.AuthClient;
import com.sportbooking.booking.client.Directory;
import com.sportbooking.booking.entity.Booking;
import com.sportbooking.booking.entity.Review;
import com.sportbooking.booking.entity.enums.BookingStatus;
import com.sportbooking.booking.exception.ApiException;
import com.sportbooking.booking.repository.BookingRepository;
import com.sportbooking.booking.repository.ReviewRepository;
import com.sportbooking.booking.util.Formats;
import com.sportbooking.booking.util.Values;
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
    private final Directory directory;

    public ReviewService(ReviewRepository reviews, BookingRepository bookings, Directory directory) {
        this.reviews = reviews;
        this.bookings = bookings;
        this.directory = directory;
    }

    @Transactional(readOnly = true)
    public CourtReviews ofCourt(Integer courtId) {
        ReviewRepository.Stats stats = reviews.statsOf(List.of(courtId)).stream().findFirst().orElse(null);
        BigDecimal average = BigDecimal.valueOf(stats == null || stats.getAverage() == null ? 0 : stats.getAverage())
                .setScale(1, RoundingMode.HALF_UP);
        List<Review> found = reviews.findByCourtIdOrderByCreatedAtDesc(courtId);
        Map<Integer, AuthClient.UserInfo> authors = directory.users(found.stream().map(Review::getUserId).toList());
        List<ReviewItem> items = found.stream()
                .map(r -> new ReviewItem(r.getId(), r.getRating(), r.getComment(), Formats.dateTime(r.getCreatedAt()),
                        authors.containsKey(r.getUserId()) ? authors.get(r.getUserId()).name() : "",
                        Formats.date(r.getBooking().getBookingDate()),
                        Formats.time(r.getBooking().getStartTime()),
                        Formats.time(r.getBooking().getEndTime())))
                .toList();
        return new CourtReviews(new ReviewSummary(stats == null ? 0 : stats.getTotal(), Formats.number(average)), items);
    }

    @Transactional(readOnly = true)
    public Eligibility eligibility(Integer courtId, Integer userId) {
        Map<Integer, Integer> reviewByBooking = reviews.findByCourtIdOrderByCreatedAtDesc(courtId).stream()
                .filter(r -> r.getUserId().equals(userId))
                .collect(Collectors.toMap(r -> r.getBooking().getId(), Review::getId));
        List<Booking> mine = bookings
                .findByCourtIdAndUserIdAndStatusInOrderByBookingDateDescStartTimeDescIdAsc(courtId, userId, REVIEWABLE);
        EligibleBooking next = mine.stream()
                .filter(b -> !reviewByBooking.containsKey(b.getId()))
                .findFirst()
                .map(b -> new EligibleBooking(b.getId(), Formats.date(b.getBookingDate()),
                        Formats.time(b.getStartTime()), Formats.time(b.getEndTime()), null))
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
                .filter(b -> b.getCourtId().equals(courtId) && REVIEWABLE.contains(b.getStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Chỉ khách đã đặt sân mới được đánh giá"));
        if (reviews.existsByUserIdAndBookingId(userId, bookingId)) {
            throw ApiException.badRequest(ALREADY_REVIEWED);
        }

        Review review = new Review();
        review.setUserId(userId);
        review.setCourtId(courtId);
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
