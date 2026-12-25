package com.sportbooking.booking.repository;

import com.sportbooking.booking.entity.Review;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, Integer> {

    @EntityGraph(attributePaths = "booking")
    List<Review> findByCourtIdOrderByCreatedAtDesc(Integer courtId);

    boolean existsByUserIdAndBookingId(Integer userId, Integer bookingId);

    interface Stats {
        Integer getCourtId();

        long getTotal();

        Double getAverage();
    }

    @Query("""
            select r.courtId as courtId, count(r) as total, avg(r.rating) as average
            from Review r where r.courtId in :courtIds group by r.courtId
            """)
    List<Stats> statsOf(@Param("courtIds") Collection<Integer> courtIds);
}
