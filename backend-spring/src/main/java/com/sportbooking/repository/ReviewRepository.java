package com.sportbooking.repository;

import com.sportbooking.entity.Review;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, Integer> {

    @EntityGraph(attributePaths = {"user", "booking", "booking.timeSlot"})
    List<Review> findByCourtIdOrderByCreatedAtDesc(Integer courtId);

    boolean existsByUserIdAndBookingId(Integer userId, Integer bookingId);

    interface Stats {
        long getTotal();

        Double getAverage();
    }

    @Query("select count(r) as total, avg(r.rating) as average from Review r where r.court.id = :courtId")
    Stats statsOf(@Param("courtId") Integer courtId);
}
