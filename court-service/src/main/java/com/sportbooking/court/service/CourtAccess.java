package com.sportbooking.court.service;

import com.sportbooking.court.entity.Court;
import com.sportbooking.court.exception.ApiException;
import com.sportbooking.court.repository.CourtRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Ownership check shared by the owner-only services. */
@Component
public class CourtAccess {

    private final CourtRepository courts;

    public CourtAccess(CourtRepository courts) {
        this.courts = courts;
    }

    public Court requireOwned(Integer courtId, Integer ownerId) {
        return (courtId == null ? java.util.Optional.<Court>empty() : courts.findById(courtId))
                .filter(court -> court.getOwnerId().equals(ownerId))
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Không có quyền"));
    }
}
