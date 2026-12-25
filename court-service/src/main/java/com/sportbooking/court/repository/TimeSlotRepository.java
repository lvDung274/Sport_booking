package com.sportbooking.court.repository;

import com.sportbooking.court.entity.TimeSlot;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TimeSlotRepository extends JpaRepository<TimeSlot, Integer> {

    List<TimeSlot> findByCourtIdOrderByStartTime(Integer courtId);

    /** Template slots, not attached to any court. */
    List<TimeSlot> findByCourtIsNullOrderByStartTime();

    boolean existsByCourtId(Integer courtId);

    /** Makes concurrent slot changes of one court wait for each other until the transaction ends. */
    @Query(value = "select cast(pg_advisory_xact_lock(hashtext('time_slots'), :courtId) as text)", nativeQuery = true)
    String lockCourt(@Param("courtId") int courtId);
}
