package com.sportbooking.repository;

import com.sportbooking.entity.TimeSlot;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TimeSlotRepository extends JpaRepository<TimeSlot, Integer> {

    List<TimeSlot> findByCourtIdOrderByStartTime(Integer courtId);

    /** Template slots, not attached to any court. */
    List<TimeSlot> findByCourtIsNullOrderByStartTime();

    boolean existsByCourtId(Integer courtId);
}
