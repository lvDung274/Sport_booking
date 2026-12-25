package com.sportbooking.court.repository;

import com.sportbooking.court.entity.CourtSchedule;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourtScheduleRepository extends JpaRepository<CourtSchedule, Integer> {

    @EntityGraph(attributePaths = "timeSlot")
    List<CourtSchedule> findByCourtIdOrderByScheduleDateAscTimeSlotStartTimeAsc(Integer courtId);

    List<CourtSchedule> findByCourtIdAndScheduleDate(Integer courtId, LocalDate scheduleDate);

    Optional<CourtSchedule> findByCourtIdAndScheduleDateAndTimeSlotId(Integer courtId, LocalDate scheduleDate, Integer timeSlotId);

    Optional<CourtSchedule> findByIdAndCourtOwnerId(Integer id, Integer ownerId);

    @Modifying(flushAutomatically = true)
    @Query("delete from CourtSchedule s where s.court.id = :courtId and s.scheduleDate = :date")
    void deleteDay(@Param("courtId") Integer courtId, @Param("date") LocalDate date);
}
