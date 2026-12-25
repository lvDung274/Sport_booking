package com.sportbooking.court.repository;

import com.sportbooking.court.entity.CourtPrice;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourtPriceRepository extends JpaRepository<CourtPrice, Integer> {

    @EntityGraph(attributePaths = "timeSlot")
    List<CourtPrice> findByCourtIdOrderByDayOfWeekAscTimeSlotStartTimeAsc(Integer courtId);

    List<CourtPrice> findByCourtIdAndDayOfWeek(Integer courtId, Integer dayOfWeek);

    Optional<CourtPrice> findByCourtIdAndTimeSlotIdAndDayOfWeek(Integer courtId, Integer timeSlotId, Integer dayOfWeek);

    Optional<CourtPrice> findByIdAndCourtOwnerId(Integer id, Integer ownerId);

    List<CourtPrice> findByCourtIdAndTimeSlotIdAndCourtOwnerId(Integer courtId, Integer timeSlotId, Integer ownerId);
}
