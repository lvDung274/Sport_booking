package com.sportbooking.booking.repository;

import com.sportbooking.booking.entity.Booking;
import com.sportbooking.booking.entity.enums.BookingStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Integer> {

    List<Booking> findByUserIdOrderByBookingDateDescStartTimeDescIdAsc(Integer userId);

    List<Booking> findByCourtIdInOrderByBookingDateDescStartTimeDescIdAsc(Collection<Integer> courtIds);

    List<Booking> findByCourtIdAndUserIdAndStatusInOrderByBookingDateDescStartTimeDescIdAsc(
            Integer courtId, Integer userId, Collection<BookingStatus> statuses);

    boolean existsByTimeSlotId(Integer timeSlotId);

    List<Booking> findByCourtId(Integer courtId);

    /** Makes concurrent bookings of one court wait for each other until the transaction ends. */
    @Query(value = "select cast(pg_advisory_xact_lock(:courtId) as text)", nativeQuery = true)
    String lockCourt(@Param("courtId") int courtId);

    Optional<Booking> findByIdAndUserId(Integer id, Integer userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id and b.userId = :userId")
    Optional<Booking> lockByIdAndUserId(@Param("id") Integer id, @Param("userId") Integer userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> lockById(@Param("id") Integer id);

    @Query("""
            select coalesce(sum(b.quantity), 0) from Booking b
            where b.courtId = :courtId and b.bookingDate = :date and b.timeSlotId = :slotId
              and b.status in :statuses
            """)
    long bookedQuantity(@Param("courtId") Integer courtId, @Param("date") LocalDate date,
            @Param("slotId") Integer slotId, @Param("statuses") Collection<BookingStatus> statuses);
}
