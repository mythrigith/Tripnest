package com.tripnest.trip;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TripRequest(
        Long destinationId,
        String title,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal budget
) {
}