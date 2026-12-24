package com.sportbooking.repository;

import com.sportbooking.entity.Booking;
import com.sportbooking.entity.enums.BookingStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Integer> {

    @EntityGraph(attributePaths = {"court", "timeSlot"})
    List<Booking> findByUserIdOrderByBookingDateDescTimeSlotStartTimeDescIdAsc(Integer userId);

    @EntityGraph(attributePaths = {"user", "court", "timeSlot"})
    List<Booking> findByCourtOwnerIdOrderByBookingDateDescTimeSlotStartTimeDescIdAsc(Integer ownerId);

    @EntityGraph(attributePaths = "timeSlot")
    List<Booking> findByCourtIdAndUserIdAndStatusInOrderByBookingDateDescTimeSlotStartTimeDescIdAsc(
            Integer courtId, Integer userId, Collection<BookingStatus> statuses);

    Optional<Booking> findByIdAndUserId(Integer id, Integer userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id and b.user.id = :userId")
    Optional<Booking> lockByIdAndUserId(@Param("id") Integer id, @Param("userId") Integer userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id and b.court.owner.id = :ownerId")
    Optional<Booking> lockByIdAndOwnerId(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    @Query("""
            select coalesce(sum(b.quantity), 0) from Booking b
            where b.court.id = :courtId and b.bookingDate = :date and b.timeSlot.id = :slotId
              and b.status in :statuses
            """)
    long bookedQuantity(@Param("courtId") Integer courtId, @Param("date") LocalDate date,
            @Param("slotId") Integer slotId, @Param("statuses") Collection<BookingStatus> statuses);
}
