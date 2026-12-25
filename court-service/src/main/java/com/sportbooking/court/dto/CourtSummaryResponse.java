package com.sportbooking.court.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** A court with its review statistics, as shown to the public. */
public record CourtSummaryResponse(@JsonUnwrapped CourtResponse court, long reviewCount, String averageRating) {
}
